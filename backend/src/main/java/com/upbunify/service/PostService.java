package com.upbunify.service;

import java.util.Base64;
import java.nio.charset.StandardCharsets;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import com.upbunify.dto.AttachmentDto;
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
import com.upbunify.model.ContentStatus;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
import com.upbunify.model.PostVote;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.FacultyRepository;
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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;

@Service
public class PostService {

    /** Mărimea coloanei posts.title (V1__baseline_schema.sql). */
    static final int MAX_TITLE_LENGTH = 150;
    /** Cea mai mare pagina de feed pe care o intoarce API-ul. */
    static final int MAX_PAGE_SIZE = 50;
    /** Câte postări fixate poate avea o comunitate (architecture §6.1). */
    static final int MAX_PINNED = 3;
    /** Cât stă un anunț nou în capul comunității lui. */
    static final Duration ANNOUNCEMENT_ON_TOP = Duration.ofDays(7);
    /** Top din feed-ul principal se uită doar la postările din ultima săptămână (architecture §8.5). */
    static final Duration TOP_WINDOW = Duration.ofDays(7);

    /** Ce comunități intră în feed-ul principal. */
    public enum FeedScope { ALL, FACULTY, FOLLOWING }

    /** Ordinea feed-ului principal (architecture §8.5). */
    public enum FeedSort { NEW, HOT, TOP }
    /** Mărimea coloanei posts.material_course (V12). */
    static final int MAX_COURSE_LENGTH = 100;
    // shortcut: biblioteca dă cele mai noi 200 de materiale, iar pagina le filtrează; cu mai multe, filtre pe server și cursor.
    static final int MAX_LIBRARY_SIZE = 200;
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
    private final PermissionService permissionService;
    private final AttachmentService attachmentService;
    private final FacultyRepository facultyRepository;
    private final NotificationService notificationService;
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
                       PermissionService permissionService,
                       AttachmentService attachmentService,
                       FacultyRepository facultyRepository,
                       NotificationService notificationService,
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
        this.permissionService = permissionService;
        this.attachmentService = attachmentService;
        this.facultyRepository = facultyRepository;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // Fără @Transactional: AI-ul și imaginea durează secunde și n-au voie să țină ocupată o conexiune la baza de date.
    // Scrierea de la final are tranzacția ei scurtă.
    public Post createPost(String title, String content, String authorUsername, String subredditName,
                          MultipartFile image, Integer filter, PostType type, MaterialDetails material,
                          List<UUID> attachmentIds) {
        validatePostTitle(title);
        validateContent(content);
        MaterialDetails checkedMaterial = checkMaterial(type, material);
        List<UUID> files = attachmentIds == null ? List.of() : attachmentIds.stream().distinct().toList();
        if (!files.isEmpty() && type != PostType.MATERIAL) {
            throw new IllegalArgumentException("Only materials can have files");
        }
        if (files.size() > AttachmentService.MAX_PER_POST) {
            throw new IllegalArgumentException("A material can have at most " + AttachmentService.MAX_PER_POST + " files");
        }
        // Verificate înainte de upload, ca un titlu prea lung sau o comunitate inexistentă să nu lase o imagine orfană.
        // Filtrul rulează înaintea formatării: după ea, /b{...} devine alte litere Unicode și filtrul nu le mai vede.
        String formattedTitle = TextFormatterUtil.formatText(contentFilterService.sanitize(title));
        TextFormatterUtil.requireMaxLength(formattedTitle, MAX_TITLE_LENGTH, "Title");
        String formattedContent = TextFormatterUtil.formatText(contentFilterService.sanitize(content));
        // Cine nu poate posta în comunitate (altă facultate) e refuzat înainte să urce o poză sau să consume AI.
        transactionTemplate.executeWithoutResult(status -> {
            Subreddit subreddit = findSubreddit(subredditName);
            Account author = findAuthor(authorUsername);
            permissionService.requireParticipation(author, subreddit);
            if (type == PostType.ANNOUNCEMENT && !permissionService.canModerate(author, subreddit)) {
                throw new ForbiddenException("Only the faculty's moderators and the admin can post announcements here");
            }
        });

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
                formattedContent = TextFormatterUtil.formatText(contentFilterService.sanitize(rawAIText));
            }
        }

        String censoredTitle = aiService.censorText(formattedTitle);
        String censoredContent = aiService.censorText(formattedContent);

        OptimizedImageResult optimizedImage = compressionFuture == null ? null : awaitImageCompression(compressionFuture);
        String imageUrl = optimizedImage == null ? null : uploadOptimizedImage(optimizedImage);
        String postContent = optimizedImage == null
                ? censoredContent
                : appendImageOptimizationBadge(censoredContent, optimizedImage);

        Post savedPost;
        try {
            savedPost = transactionTemplate.execute(status -> {
                Account author = findAuthor(authorUsername);
                Subreddit subreddit = findSubreddit(subredditName);

                // Fără imagine filtrul nu s-a aplicat pe nimic, deci nu-l salvăm.
                Post post = new Post(censoredTitle, postContent, author, subreddit, imageUrl, imageUrl == null ? null : filter);
                post.setType(type);
                post.setMaterial(checkedMaterial);
                Post saved = postRepository.save(post);
                postVoteRepository.save(new PostVote(author, saved, PostVote.UPVOTE));
                attachmentService.link(saved.getId(), files, author.getId());
                subredditRepository.changePostCount(subreddit.getId(), 1);
                return saved;
            });
        } catch (RuntimeException exception) {
            // Poza e deja urcată, dar nicio postare nu o mai arată: altfel ar rămâne publică în bucket.
            imageUploadService.delete(imageUrl);
            throw exception;
        }

        LOGGER.info("Post created successfully with ID: {} in subreddit: {} by author: {}", savedPost.getId(), subredditName, authorUsername);
        // După commit, ca o notificare nescrisă să nu strice anunțul.
        if (type == PostType.ANNOUNCEMENT) {
            notificationService.announcementPosted(savedPost.getId());
        }
        return savedPost;
    }

    /** Detaliile unui material, verificate; null la celelalte tipuri (ce au trimis atunci se ignoră). */
    private MaterialDetails checkMaterial(PostType type, MaterialDetails material) {
        if (type != PostType.MATERIAL) {
            return null;
        }
        if (material == null || material.courseName() == null || material.courseName().isBlank()
                || material.studyYear() == null || material.semester() == null || material.kind() == null) {
            throw new IllegalArgumentException("A material needs its course, year, semester and kind");
        }
        String course = contentFilterService.sanitize(material.courseName().trim());
        if (course.codePointCount(0, course.length()) > MAX_COURSE_LENGTH) {
            throw new IllegalArgumentException("Course name must not exceed " + MAX_COURSE_LENGTH + " characters");
        }
        if (material.studyYear() < 1 || material.studyYear() > 6) {
            throw new IllegalArgumentException("Study year must be between 1 and 6");
        }
        if (material.semester() != 1 && material.semester() != 2) {
            throw new IllegalArgumentException("Semester must be 1 or 2");
        }
        return new MaterialDetails(course, material.studyYear(), material.semester(), material.kind());
    }

    private Account findAuthor(String authorUsername) {
        return accountRepository.findByUsername(authorUsername)
                .orElseThrow(() -> {
                    LOGGER.warn("Create post failed: author not found with username: {}", authorUsername);
                    return new IllegalArgumentException("Author not found");
                });
    }

    private Subreddit findSubreddit(String subredditName) {
        return subredditRepository.findByName(subredditName)
                .orElseThrow(() -> {
                    LOGGER.warn("Create post failed: community not found: {}", subredditName);
                    return new IllegalArgumentException("Community not found");
                });
    }

    @Transactional(readOnly = true)
    public Post getPostById(UUID postId) {
        return postRepository.findByIdWithAuthorAndSubreddit(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
    }

    /**
     * O pagină din feed-ul principal: toate comunitățile, cele ale facultății tale sau cele urmărite, sortată
     * NEW, HOT sau TOP (doar ultimele 7 zile), opțional doar cu un tip de postare. Cursorul ține momentul primei
     * pagini și câte postări au venit deja, așa că postările apărute între timp nu mută paginile.
     */
    @Transactional(readOnly = true)
    public PageResponse<PostDto.PostResponse> getHomeFeed(FeedScope scope, FeedSort sort, PostType type,
                                                          String cursor, int limit, String currentUsername) {
        int size = Math.clamp(limit, 1, MAX_PAGE_SIZE);
        Instant asOf = Instant.now();
        int offset = 0;
        if (cursor != null && !cursor.isBlank()) {
            Map.Entry<Instant, Integer> read = readCursor(cursor, Integer::parseInt);
            asOf = read.getKey();
            offset = read.getValue();
            if (offset < 0) {
                throw new IllegalArgumentException("Invalid cursor");
            }
        }

        short facultyId = 0;
        long followerId = 0;
        if (scope != FeedScope.ALL) {
            Account account = currentUsername == null ? null : accountRepository.findByUsername(currentUsername).orElse(null);
            if (account == null) {
                throw new UnauthorizedException("Log in to see this feed");
            }
            if (scope == FeedScope.FOLLOWING) {
                followerId = account.getId();
            } else if (account.getFaculty() == null) {
                return new PageResponse<>(List.of(), null); // adminul n-are facultate
            } else {
                facultyId = account.getFaculty().getId();
            }
        }

        Instant since = sort == FeedSort.TOP ? asOf.minus(TOP_WINDOW) : Instant.EPOCH;
        List<UUID> ids = postRepository.findHomeFeedIds(sort.name(), asOf, since, type == null ? "" : type.name(),
                facultyId, followerId, size + 1, offset);
        String nextCursor = null;
        if (ids.size() > size) {
            ids = ids.subList(0, size);
            nextCursor = writeCursor(asOf, offset + size);
        }
        Map<UUID, Post> byId = new HashMap<>();
        postRepository.findWithAuthorAndSubredditByIdIn(ids).forEach(post -> byId.put(post.getId(), post));
        // În ordinea din query; o postare ștearsă între cele două citiri lipsește.
        List<Post> posts = ids.stream().map(byId::get).filter(Objects::nonNull).toList();
        return new PageResponse<>(toPostResponses(posts, currentUsername), nextCursor);
    }

    /**
     * O pagină din feed-ul unei comunități, cele mai noi primele, fără postările șterse; prima pagină începe cu
     * cele fixate și anunțurile recente. Cursorul e (createdAt, id) al ultimei postări primite: o postare nouă
     * apărută între două pagini nu dublează și nu sare nimic.
     */
    @Transactional(readOnly = true)
    public PageResponse<PostDto.PostResponse> getCommunityFeed(
            String subredditName, String cursor, int limit, String currentUsername) {
        int size = Math.clamp(limit, 1, MAX_PAGE_SIZE);
        Instant before = FEED_START;
        UUID beforeId = FEED_START_ID;
        boolean firstPage = cursor == null || cursor.isBlank();
        Instant announcementsSince = Instant.now().minus(ANNOUNCEMENT_ON_TOP);
        if (!firstPage) {
            Map.Entry<Instant, UUID> read = readCursor(cursor, UUID::fromString);
            before = read.getKey();
            beforeId = read.getValue();
        }

        // Cerem una in plus ca sa stim daca mai urmeaza o pagina.
        Pageable page = PageRequest.of(0, size + 1);
        List<Post> posts = postRepository.findSubredditFeedPage(subredditName, announcementsSince, before, beforeId, page);

        String nextCursor = null;
        if (posts.size() > size) {
            posts = posts.subList(0, size);
            Post last = posts.get(size - 1);
            nextCursor = writeCursor(last.getCreatedAt(), last.getId());
        }
        if (firstPage) {
            // Prima pagină a comunității începe cu postările fixate și anunțurile din ultima săptămână.
            // shortcut: toate anunțurile din ultimele 7 zile vin pe prima pagină; ajunge cât timp sunt câteva pe săptămână.
            List<Post> top = new ArrayList<>(postRepository.findCommunityTop(subredditName, announcementsSince));
            top.addAll(posts);
            posts = top;
        }
        return new PageResponse<>(toPostResponses(posts, currentUsername), nextCursor);
    }

    /** Cursorul unei pagini: momentul și restul (offset-ul sau id-ul), în base64. */
    private static String writeCursor(Instant moment, Object rest) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((moment + "|" + rest).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Citește un cursor scris de writeCursor; orice altceva e 400 (IllegalArgumentException). Momentul trebuie să fie
     * între 1970 și FEED_START: o dată pe care Postgres n-o poate ține ar ieși altfel ca 409 „conflict”.
     */
    private static <T> Map.Entry<Instant, T> readCursor(String cursor, Function<String, T> readRest) {
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split("\\|", 2);
            Instant moment = Instant.parse(parts[0]);
            if (moment.isBefore(Instant.EPOCH) || moment.isAfter(FEED_START)) {
                throw new IllegalArgumentException();
            }
            return Map.entry(moment, readRest.apply(parts[1]));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid cursor");
        }
    }

    @Transactional(readOnly = true)
    public List<PostDto.PostResponse> getFacultyMaterials(String slug, String currentUsername) {
        if (!facultyRepository.existsBySlug(slug)) {
            throw new ResourceNotFoundException("Faculty not found: " + slug);
        }
        return toPostResponses(postRepository.findFacultyMaterials(slug, PageRequest.of(0, MAX_LIBRARY_SIZE)), currentUsername);
    }

    /**
     * Fixează sau desprinde o postare în capul comunității ei: doar moderatorii facultății și adminul, cel mult
     * MAX_PINNED postări fixate per comunitate. O cerere repetată nu schimbă nimic.
     */
    @Transactional
    public Post setPinned(UUID id, boolean pinned, String currentUsername) {
        Post post = postRepository.findByIdWithAuthorAndSubreddit(id)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + id));
        Account moderator = accountRepository.findByUsername(currentUsername).orElse(null);
        permissionService.requireActive(moderator);
        if (!permissionService.canModerate(moderator, post.getSubreddit())) {
            throw new ForbiddenException("Only the faculty's moderators and the admin can pin posts here");
        }
        if (!pinned) {
            post.setPinnedAt(null);
        } else if (post.getPinnedAt() == null) {
            if (post.isDeleted() || !post.isPublished()) {
                throw new IllegalArgumentException("Only public posts can be pinned");
            }
            // Blocat până la commit: alt moderator care fixează acum în aceeași comunitate așteaptă și vede numărul nou.
            subredditRepository.lockById(post.getSubreddit().getId());
            if (postRepository.countBySubreddit_IdAndPinnedAtIsNotNullAndDeletedAtIsNull(post.getSubreddit().getId()) >= MAX_PINNED) {
                throw new IllegalArgumentException("A community can have at most " + MAX_PINNED + " pinned posts. Unpin one first.");
            }
            post.setPinnedAt(Instant.now());
        }
        LOGGER.info("Post {} {} by {}", id, pinned ? "pinned" : "unpinned", currentUsername);
        return post;
    }

    // Fără @Transactional, ca createPost: autorul se verifică într-o citire scurtă (înaintea AI-ului, ca un străin
    // să nu consume apeluri AI), cenzura rulează fără conexiune ocupată, iar scrierea are tranzacția ei.
    public Post updatePost(UUID id, UpdatePostRequest request, String currentUsername) {
        // Un cont suspendat nu-și mai editează postările; ștergerea rămâne voie.
        permissionService.requireActive(findOwnPost(id, currentUsername).getAuthor());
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
        // Ca la comentarii: textul unei postări șterse nu mai apare nicăieri, deci nici nu se mai editează.
        if (post.isDeleted()) {
            throw new IllegalArgumentException("Cannot update a deleted post");
        }
        if (!post.isPublished()) {
            throw new IllegalArgumentException("A moderator hid or removed this post, so it cannot be edited");
        }

        if (post.getAuthor() == null || !currentUsername.equals(post.getAuthor().getUsername())) {
            LOGGER.warn(
                    "Update post failed: user '{}' is not the author of post ID: {}", currentUsername, id);
            throw new ForbiddenException("Only the post author can update it");
        }
        return post;
    }

    private String censoredTitle(String title) {
        validatePostTitle(title);
        String formattedTitle = TextFormatterUtil.formatText(contentFilterService.sanitize(title.trim()));
        TextFormatterUtil.requireMaxLength(formattedTitle, MAX_TITLE_LENGTH, "Title");
        return aiService.censorText(formattedTitle);
    }

    private String censoredContent(String content) {
        validateContent(content);
        return aiService.censorText(TextFormatterUtil.formatText(contentFilterService.sanitize(content)));
    }

    /** Doar autorul; un moderator scoate postarea (ModerationService, cu motiv), nu o șterge. */
    @Transactional
    public void deletePost(UUID id, String currentUsername) {
        // Blocată: o ascundere simultană (ModerationService) nu scade și ea post_count.
        Post post = postRepository.findByIdForUpdate(id)
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "Delete post failed: post not found with ID: {}", id);
                    return new ResourceNotFoundException("Post not found: " + id);
                });

        if (post.getAuthor() == null || !currentUsername.equals(post.getAuthor().getUsername())) {
            LOGGER.warn("Delete post failed: user '{}' is not the author of post ID: {}", currentUsername, id);
            throw new ForbiddenException("Only the post author can delete it. Moderators remove posts instead.");
        }

        boolean counted = post.isPublished();
        if (postRepository.softDeleteIfLive(id, Instant.now()) == 1) {
            if (counted && post.getSubreddit() != null) {
                subredditRepository.changePostCount(post.getSubreddit().getId(), -1);
            }
            // The photo is never shown again ([deleted] hides it), so it should not stay public in the bucket.
            imageUploadService.delete(post.getImageUrl());
            attachmentService.deleteForPost(id);
        }
        LOGGER.info(
                "Post deleted successfully with ID: {} by author: {}", id, currentUsername);
    }

    private void validatePostTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is required and cannot be blank");
        }
        // În caractere, ca baza de date: un titlu deja formatat (litere îngroșate) revine la editare neschimbat.
        int length = title.codePointCount(0, title.length());
        if (length < 3 || length > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Title must be between 3 and " + MAX_TITLE_LENGTH + " characters");
        }
    }

    private void validateContent(String content) {
        if (content != null && content.codePointCount(0, content.length()) > 10000) {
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
        Map<UUID, List<AttachmentDto>> files = attachmentService.forPosts(postIds);
        // Contul se caută doar pentru o postare ascunsă sau scoasă; în feed-uri toate sunt publicate.
        Account viewer = currentUsername == null || posts.stream().allMatch(Post::isPublished)
                ? null : accountRepository.findByUsername(currentUsername).orElse(null);

        return posts.stream()
                .map(post -> {
                    long[] counts = voteCounts.getOrDefault(post.getId(), new long[]{0L, 0L});
                    long upvotes = counts[0];
                    long downvotes = counts[1];
                    long commentCount = commentCounts.getOrDefault(post.getId(), 0L);
                    String userVote = userVotes.get(post.getId());
                    return buildPostResponse(post, upvotes, downvotes, commentCount, userVote,
                            files.getOrDefault(post.getId(), List.of()),
                            post.isPublished() || permissionService.canSee(viewer, post));
                })
                .toList();
    }

    private PostDto.PostResponse buildPostResponse(Post post, long upvotes, long downvotes, long commentCount,
                                                   String userVote, List<AttachmentDto> files, boolean visible) {

        String title = post.getTitle();
        String content = post.getContent();
        String imageUrl = post.getImageUrl();
        String authorName = "unknown";


        if (post.getAuthor() != null) {
            if (post.getAuthor().isDeleted()) {
                authorName = "[deleted]";
            } else {
                authorName = post.getAuthor().getUsername();
            }
        }

        // Ștearsă de autor sau scoasă de un moderator: rămâne doar locul ei, cu comentariile.
        boolean gone = post.isDeleted() || !visible;
        if (gone) {
            String placeholder = post.isDeleted() ? "[deleted]" : "[removed]";
            title = placeholder;
            content = placeholder;
            imageUrl = null;
            authorName = placeholder;
        }

        String subredditName = (post.getSubreddit() != null) ? post.getSubreddit().getName() : "unknown";

        return new PostDto.PostResponse(
                post.getId(),
                title,
                content,
                imageUrl,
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
                post.isDeleted(),
                post.getSubreddit() != null && post.getSubreddit().getFaculty() != null
                        ? post.getSubreddit().getFaculty().getCode() : null,
                post.getType(),
                !gone && post.getPinnedAt() != null,
                gone ? null : post.getMaterial(),
                gone ? List.of() : files,
                visible ? post.getStatus() : ContentStatus.REMOVED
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
