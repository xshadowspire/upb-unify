package com.upbunify.service;

import java.util.Base64;
import java.nio.charset.StandardCharsets;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import com.upbunify.dto.PageResponse;
import com.upbunify.dto.OptimizedImageResult;
import com.upbunify.dto.PostDto;
import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.exception.ImageSizeExceededException;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.ImageStatus;
import com.upbunify.model.Post;
import com.upbunify.model.PostVote;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.PostVoteRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.util.TextFormatterUtil;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

@Service
public class PostService {

    /** Mărimea coloanei posts.title (V1__baseline_schema.sql). */
    static final int MAX_TITLE_LENGTH = 150;
    /** Cea mai mare pagina de feed pe care o intoarce API-ul. */
    static final int MAX_PAGE_SIZE = 50;
    // Prima pagina porneste de dupa orice postare reala.
    private static final Instant FEED_START = Instant.parse("9999-12-31T23:59:59Z");
    private static final UUID FEED_START_ID = new UUID(-1L, -1L);

    private final PostRepository postRepository;
    private final SubredditRepository subredditRepository;
    private final AccountRepository accountRepository;
    private final PostVoteRepository postVoteRepository;
    private final CommentRepository commentRepository;
    private static final Logger LOGGER = LoggerFactory.getLogger(PostService.class);
    private final ImageUploadService imageUploadService;
    private final ImageOptimizationService imageOptimizationService;
    private final ImageEditService imageEditService;
    private final Executor imageThreadPool;
    private final FastContentFilterService contentFilterService;
    private final AiService aiService;
    private final TransactionTemplate transactionTemplate;

    public PostService(PostRepository postRepository,
                       SubredditRepository subredditRepository,
                       AccountRepository accountRepository,
                       PostVoteRepository postVoteRepository,
                       CommentRepository commentRepository,
                       ImageUploadService imageUploadService,
                       ImageOptimizationService imageOptimizationService,
                       ImageEditService imageEditService,
                       @Qualifier("imageThreadPool") Executor imageThreadPool,
                       FastContentFilterService contentFilterService, AiService aiService,
                       PlatformTransactionManager transactionManager) {
        this.postRepository = postRepository;
        this.subredditRepository = subredditRepository;
        this.accountRepository = accountRepository;
        this.postVoteRepository = postVoteRepository;
        this.commentRepository = commentRepository;
        this.imageUploadService = imageUploadService;
        this.imageOptimizationService = imageOptimizationService;
        this.imageEditService = imageEditService;
        this.imageThreadPool = imageThreadPool;
        this.contentFilterService = contentFilterService;
        this.aiService = aiService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // Fără @Transactional: AI-ul și imaginea durează secunde și n-au voie să țină ocupată o conexiune la baza de date.
    // Scrierea de la final are tranzacția ei scurtă.
    public Post createPost(String title, String content, String authorUsername, String subredditName,
                          MultipartFile image, Integer filter) {
        validatePostTitle(title);
        validateContent(content);
        // Verificate înainte de upload, ca un titlu prea lung sau o comunitate inexistentă să nu lase o imagine orfană.
        String formattedTitle = contentFilterService.sanitize(TextFormatterUtil.formatText(title));
        TextFormatterUtil.requireMaxLength(formattedTitle, MAX_TITLE_LENGTH, "Title");
        String formattedContent = contentFilterService.sanitize(TextFormatterUtil.formatText(content));
        if (!subredditRepository.existsByName(subredditName)) {
            LOGGER.warn("Create post failed: subreddit not found: {}", subredditName);
            throw new IllegalArgumentException("Subreddit not found");
        }

        CompletableFuture<OptimizedImageResult> compressionFuture = null;
        if (image != null && !image.isEmpty()) {
            imageOptimizationService.validateUpload(image);
            // Read and bound the upload while its request stream is still open; never materialize raw bytes.
            byte[] resizedBytes = imageOptimizationService.downscaleForFiltering(image);
            compressionFuture = startImageProcessing(resizedBytes, image.getSize(), filter);
        }

        if(formattedContent != null && !formattedContent.isBlank() && formattedContent.length() > 100){
            String aiSummary = aiService.generateSummary(title, content);
            // Rezumatul lipsește când AI-ul e dezactivat sau nu a răspuns.
            if (aiSummary != null && !aiSummary.isBlank()) {
                String rawAIText = "/b{[AI Summary]:} " + "  \n\n" + aiSummary + "\r\n\r\n ──────────────────────── \r\n\r\n" + formattedContent;
                formattedContent = contentFilterService.sanitize(TextFormatterUtil.formatText(rawAIText));
            }
        }

        String censoredTitle = aiService.censorText(formattedTitle);
        String censoredContent = aiService.censorText(formattedContent);

        OptimizedImageResult optimizedImage = compressionFuture == null ? null : awaitImageCompression(compressionFuture);
        String imageUrl = optimizedImage == null ? null : uploadOptimizedImage(optimizedImage);
        String postContent = optimizedImage == null
                ? censoredContent
                : appendImageOptimizationBadge(censoredContent, optimizedImage);

        Post savedPost = transactionTemplate.execute(status -> {
            Account author = accountRepository.findByUsername(authorUsername)
                    .orElseThrow(() -> {
                        LOGGER.warn("Create post failed: author not found with username: {}", authorUsername);
                        return new IllegalArgumentException("Author not found");
                    });
            Subreddit subreddit = subredditRepository.findByName(subredditName)
                    .orElseThrow(() -> {
                        LOGGER.warn("Create post failed: subreddit not found: {}", subredditName);
                        return new IllegalArgumentException("Subreddit not found");
                    });

            Post post = new Post(censoredTitle, postContent, author, subreddit, imageUrl, filter);
            post.setImageStatus(imageUrl == null ? null : ImageStatus.COMPLETED);
            Post saved = postRepository.save(post);
            postVoteRepository.save(new PostVote(author, saved, PostVote.UPVOTE));
            subredditRepository.changePostCount(subreddit.getId(), 1);
            return saved;
        });

        LOGGER.info("Post created successfully with ID: {} in subreddit: {} by author: {}", savedPost.getId(), subredditName, authorUsername);
        return savedPost;
    }

    @Transactional(readOnly = true)
    public Post getPostById(UUID postId) {
        if (postId == null) {
            throw new IllegalArgumentException("Post ID cannot be null");
        }
        return postRepository.findByIdWithAuthorAndSubreddit(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
    }

    /**
     * O pagina din feed (toate comunitatile sau una), cele mai noi primele, fara postarile sterse.
     * Cursorul e (createdAt, id) al ultimei postari primite: o postare noua aparuta intre doua pagini
     * nu dubleaza si nu sare nimic.
     */
    @Transactional(readOnly = true)
    public PageResponse<PostDto.PostResponse> getFeedPage(
            String subredditName, String cursor, int limit, String currentUsername) {
        int size = Math.clamp(limit, 1, MAX_PAGE_SIZE);
        Instant before = FEED_START;
        UUID beforeId = FEED_START_ID;
        if (cursor != null && !cursor.isBlank()) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split("\\|", 2);
                before = Instant.parse(parts[0]);
                beforeId = UUID.fromString(parts[1]);
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Invalid cursor");
            }
        }

        // Cerem una in plus ca sa stim daca mai urmeaza o pagina.
        Pageable page = PageRequest.of(0, size + 1);
        List<Post> posts = subredditName == null || subredditName.isBlank()
                ? postRepository.findFeedPage(before, beforeId, page)
                : postRepository.findSubredditFeedPage(subredditName, before, beforeId, page);

        String nextCursor = null;
        if (posts.size() > size) {
            posts = posts.subList(0, size);
            Post last = posts.get(size - 1);
            nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    (last.getCreatedAt() + "|" + last.getId()).getBytes(StandardCharsets.UTF_8));
        }
        return new PageResponse<>(toPostResponses(posts, currentUsername), nextCursor);
    }

    // Fără @Transactional, ca createPost: autorul se verifică într-o citire scurtă (înaintea AI-ului, ca un străin
    // să nu consume apeluri AI), cenzura rulează fără conexiune ocupată, iar scrierea are tranzacția ei.
    public Post updatePost(UUID id, UpdatePostRequest request, String currentUsername) {
        if (id == null) {
            LOGGER.warn("Update post failed: post ID is null");
            throw new IllegalArgumentException("Post ID cannot be null");
        }
        if (currentUsername == null || currentUsername.isBlank()) {
            LOGGER.warn("Update post failed: missing authenticated username");
            throw new UnauthorizedException("Authentication is required");
        }
        if (request == null) {
            LOGGER.warn("Update post failed: request body is null");
            throw new IllegalArgumentException("Request body cannot be null");
        }

        findOwnPost(id, currentUsername);
        String newTitle = request.getTitle() == null ? null : censoredTitle(request.getTitle());
        String newContent = request.getContent() == null ? null : censoredContent(request.getContent());

        // Recitită în tranzacție: entitatea de dinaintea AI-ului e detașată.
        Post savedPost = transactionTemplate.execute(status -> {
            Post post = findOwnPost(id, currentUsername);
            if (newTitle != null) {
                post.setTitle(newTitle);
            }
            if (newContent != null) {
                post.setContent(newContent);
            }
            post.setUpdatedAt(Instant.now());
            return postRepository.save(post);
        });
        LOGGER.info(
                "Post updated successfully with ID: {} by author: {}", id, currentUsername);
        return savedPost;
    }

    /** Postarea cu autorul și comunitatea încărcate: controllerul le citește după ce tranzacția s-a închis. */
    private Post findOwnPost(UUID id, String currentUsername) {
        Post post = postRepository.findByIdWithAuthorAndSubreddit(id)
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "Update post failed: post not found with ID: {}", id);
                    return new ResourceNotFoundException("Post not found: " + id);
                });

        if (post.getAuthor() == null || !currentUsername.equals(post.getAuthor().getUsername())) {
            LOGGER.warn(
                    "Update post failed: user '{}' is not the author of post ID: {}", currentUsername, id);
            throw new ForbiddenException("Only the post author can update it");
        }
        return post;
    }

    private String censoredTitle(String title) {
        validatePostTitle(title);
        String formattedTitle = contentFilterService.sanitize(TextFormatterUtil.formatText(title.trim()));
        TextFormatterUtil.requireMaxLength(formattedTitle, MAX_TITLE_LENGTH, "Title");
        return aiService.censorText(formattedTitle);
    }

    private String censoredContent(String content) {
        validateContent(content);
        return aiService.censorText(contentFilterService.sanitize(TextFormatterUtil.formatText(content)));
    }

    @Transactional(readOnly = true)
    public String resolveUserVote(Post post, String username) {
        if (post == null || username == null || username.isBlank()) {
            return null;
        }
        return postVoteRepository.findVoteTypeByPostIdAndAccountUsername(post.getId(), username)
                .map(voteType -> voteType == PostVote.UPVOTE ? "up" : "down")
                .orElse("none");
    }

    @Transactional
    public void deletePost(UUID id, String currentUsername) {
        if (id == null) {
            LOGGER.warn("Delete post failed: post ID is null");
            throw new IllegalArgumentException("Post ID cannot be null");
        }
        if (currentUsername == null || currentUsername.isBlank()) {
            LOGGER.warn("Delete post failed: missing authenticated username");
            throw new UnauthorizedException("Authentication is required");
        }

        Post post = postRepository.findById(id)
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "Delete post failed: post not found with ID: {}", id);
                    return new ResourceNotFoundException("Post not found: " + id);
                });

        if (post.getAuthor() == null || !currentUsername.equals(post.getAuthor().getUsername())) {
            LOGGER.warn(
                    "Delete post failed: user '{}' is not the author of post ID: {}", currentUsername, id);
            throw new ForbiddenException("Only the post author can delete it");
        }

        if(!post.isDeleted()){
            post.softDelete();
            postRepository.save(post);
            if (post.getSubreddit() != null) {
                subredditRepository.changePostCount(post.getSubreddit().getId(), -1);
            }
            // The photo is never shown again ([deleted] hides it), so it should not stay public in the bucket.
            imageUploadService.delete(post.getImageUrl());
        }
        LOGGER.info(
                "Post deleted successfully with ID: {} by author: {}", id, currentUsername);
    }

    private void validatePostTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is required and cannot be blank");
        }
        if (title.length() < 3 || title.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Title must be between 3 and " + MAX_TITLE_LENGTH + " characters");
        }
    }

    private void validateContent(String content) {
        if (content != null && content.length() > 10000) {
            throw new IllegalArgumentException("Content must not exceed 10000 characters");
        }
    }

    private CompletableFuture<OptimizedImageResult> startImageProcessing(byte[] resizedBytes, long originalSizeBytes, Integer filter) {
        // Pool-ul folosește CallerRunsPolicy: când e plin, sarcina rulează pe firul cererii.
        return CompletableFuture.supplyAsync(
                () -> processImage(resizedBytes, originalSizeBytes, filter),
                imageThreadPool);
    }

    private OptimizedImageResult processImage(byte[] resizedBytes, long originalSizeBytes, Integer filter) {
        // Only the bounded JPEG is retained after the request thread releases the upload stream.
        byte[] filteredBytes = filter == null
                ? resizedBytes
                : imageEditService.applyFilter(resizedBytes, filter);
        return imageOptimizationService.optimize(filteredBytes, "image/jpeg", originalSizeBytes);
    }

    private OptimizedImageResult awaitImageCompression(CompletableFuture<OptimizedImageResult> compressionFuture) {
        try {
            return compressionFuture.join();
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            if (cause instanceof ImageSizeExceededException imageSizeExceededException) {
                throw imageSizeExceededException;
            }
            if (cause instanceof IllegalArgumentException illegalArgumentException) {
                throw illegalArgumentException;
            }
            LOGGER.error("Image compression failed: {}", cause.getMessage(), cause);
            throw new IllegalArgumentException("Image could not be processed.", cause);
        } catch (Exception exception) {
            compressionFuture.cancel(true);
            LOGGER.error("Image compression was interrupted: {}", exception.getMessage(), exception);
            throw new IllegalArgumentException("Image could not be processed.", exception);
        }
    }

    private String uploadOptimizedImage(OptimizedImageResult optimizedImage) {
        try {
            // downscaleForFiltering produce mereu JPEG, iar filtrul .NET păstrează formatul.
            return imageUploadService.upload(
                    optimizedImage.getInputStream(),
                    optimizedImage.getOptimizedSizeBytes(),
                    optimizedImage.getContentType(),
                    ".jpg");
        } catch (ImageSizeExceededException | IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            LOGGER.error("Image upload to storage failed: {}", exception.getMessage(), exception);
            throw new IllegalArgumentException("Image upload failed. Please try again.", exception);
        }
    }

    private String appendImageOptimizationBadge(String content, OptimizedImageResult optimizedImage) {
        if (!optimizedImage.isOptimized() || optimizedImage.getSavedPercentage() <= 0D) {
            return content;
        }

        long savedPercentage = Math.max(1L, Math.round(optimizedImage.getSavedPercentage()));
        String badge = String.format(
                Locale.US,
                "\u26A1 *Image optimized: %s \u2794 %.1f KB (-%d%% storage saved)*",
                formatOriginalImageSize(optimizedImage.getOriginalSizeBytes()),
                optimizedImage.getOptimizedSizeBytes() / 1024D,
                savedPercentage);
        return (content == null ? "" : content) + "\n\n" + badge;
    }

    private String formatOriginalImageSize(long sizeBytes) {
        if (sizeBytes >= 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", sizeBytes / (1024D * 1024D));
        }
        return String.format(Locale.US, "%.1f KB", sizeBytes / 1024D);
    }

    @Transactional(readOnly = true)
    public List<PostDto.PostResponse> toPostResponses(List<Post> posts, String currentUsername) {
        if (posts == null || posts.isEmpty()) {
            return List.of();
        }

        List<UUID> postIds = posts.stream().map(Post::getId).toList();
        Map<UUID, long[]> voteCounts = loadPostVoteCounts(postIds);
        Map<UUID, Long> commentCounts = loadCommentCounts(postIds);
        Map<UUID, String> userVotes = loadUserVotes(postIds, currentUsername);

        return posts.stream()
                .map(post -> {
                    long[] counts = voteCounts.getOrDefault(post.getId(), new long[]{0L, 0L});
                    long upvotes = counts[0];
                    long downvotes = counts[1];
                    long commentCount = commentCounts.getOrDefault(post.getId(), 0L);
                    String userVote = userVotes.get(post.getId());
                    return buildPostResponse(post, upvotes, downvotes, commentCount, userVote);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public PostDto.PostResponse toPostResponse(Post post, String userVote) {
        long upvotes = 0L;
        long downvotes = 0L;
        for (Object[] row : postVoteRepository.countGroupedByPostId(post.getId())) {
            short type = ((Number) row[0]).shortValue();
            long count = ((Number) row[1]).longValue();
            if (type == PostVote.UPVOTE) {
                upvotes = count;
            } else if (type == PostVote.DOWNVOTE) {
                downvotes = count;
            }
        }
        long commentCount = commentRepository.countByPost_Id(post.getId());
        return buildPostResponse(post, upvotes, downvotes, commentCount, userVote);
    }

    private PostDto.PostResponse buildPostResponse(
            Post post, long upvotes, long downvotes, long commentCount, String userVote) {

        String title = post.getTitle();
        String content = post.getContent();
        String imageUrl = post.getImageUrl();
        String imageStatus = post.getImageStatus() != null ? post.getImageStatus().name() : null;
        String authorName = "unknown";


        if (post.getAuthor() != null) {
            if (post.getAuthor().isDeleted()) {
                authorName = "[deleted]";
            } else {
                authorName = post.getAuthor().getUsername();
            }
        }

        if (post.isDeleted()) {
            title = "[deleted]";
            content = "[deleted]";
            imageUrl = null;
            imageStatus = null;
            authorName = "[deleted]";
        }

        String subredditName = (post.getSubreddit() != null) ? post.getSubreddit().getName() : "unknown";

        return new PostDto.PostResponse(
                post.getId(),
                title,
                content,
                imageUrl,
                imageStatus,
                post.getFilter(),
                authorName,
                subredditName,
                upvotes,
                downvotes,
                upvotes - downvotes,
                commentCount,
                userVote,
                post.getCreatedAt() != null ? post.getCreatedAt().toString() : null,
                post.getUpdatedAt() != null ? post.getUpdatedAt().toString() : null,
                post.isDeleted()
        );
    }

    private Map<UUID, long[]> loadPostVoteCounts(Collection<UUID> postIds) {
        Map<UUID, long[]> counts = new HashMap<>();
        for (Object[] row : postVoteRepository.countGroupedByPostIds(postIds)) {
            UUID postId = (UUID) row[0];
            short voteType = ((Number) row[1]).shortValue();
            long count = ((Number) row[2]).longValue();
            long[] bucket = counts.computeIfAbsent(postId, id -> new long[]{0L, 0L});
            if (voteType == PostVote.UPVOTE) {
                bucket[0] = count;
            } else if (voteType == PostVote.DOWNVOTE) {
                bucket[1] = count;
            }
        }
        return counts;
    }

    private Map<UUID, Long> loadCommentCounts(Collection<UUID> postIds) {
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : commentRepository.countGroupedByPostIds(postIds)) {
            counts.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private Map<UUID, String> loadUserVotes(Collection<UUID> postIds, String currentUsername) {
        Map<UUID, String> userVotes = new HashMap<>();
        if (currentUsername == null || currentUsername.isBlank()) {
            return userVotes;
        }

        Optional<Account> account = accountRepository.findByUsername(currentUsername);
        if (account.isEmpty()) {
            return userVotes;
        }

        for (Object[] row : postVoteRepository.findVoteTypesByPostIdsAndAccountId(
                postIds, account.get().getId())) {
            UUID postId = (UUID) row[0];
            short voteType = ((Number) row[1]).shortValue();
            userVotes.put(postId, voteType == PostVote.UPVOTE ? "up" : "down");
        }

        for (UUID postId : postIds) {
            userVotes.putIfAbsent(postId, "none");
        }
        return userVotes;
    }
}
