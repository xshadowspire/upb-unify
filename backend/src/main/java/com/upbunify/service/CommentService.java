package com.upbunify.service;

import com.upbunify.dto.CommentResponse;
import com.upbunify.dto.CreateCommentRequest;
import com.upbunify.dto.UpdateCommentRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.dto.VoteResponse;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.ContentStatus;
import com.upbunify.model.Comment;
import com.upbunify.model.CommentVote;
import com.upbunify.model.Post;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.VoteRepository;
import com.upbunify.util.TextFormatterUtil;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CommentService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CommentService.class);
    /** Mărimea coloanei comments.content (V1__baseline_schema.sql). */
    private static final int MAX_COMMENT_LENGTH = 1000;
    /**
     * Comentariul de sus e nivelul 1. Fără limită, un lanț de ~250 de răspunsuri depășește adâncimea
     * maximă a JSON-ului (Jackson: 500) și pagina postării nu se mai încarcă. Același număr e în CommentThread.jsx.
     */
    static final int MAX_COMMENT_LEVEL = 15;

    private final CommentRepository commentRepository;
    private final VoteRepository voteRepository;
    private final PostRepository postRepository;
    private final AccountRepository accountRepository;
    private final FastContentFilterService contentFilterService;
    private final AiService aiService;
    private final AuthenticationService authenticationService;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;

    public CommentService(CommentRepository commentRepository,
                          VoteRepository voteRepository,
                          PostRepository postRepository,
                          AccountRepository accountRepository,
                          FastContentFilterService contentFilterService,
                          AiService aiService,
                          AuthenticationService authenticationService,
                          PermissionService permissionService,
                          NotificationService notificationService,
                          PlatformTransactionManager transactionManager) {
        this.commentRepository = commentRepository;
        this.voteRepository = voteRepository;
        this.postRepository = postRepository;
        this.accountRepository = accountRepository;
        this.contentFilterService = contentFilterService;
        this.aiService = aiService;
        this.authenticationService = authenticationService;
        this.permissionService = permissionService;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // Fără @Transactional: cenzura AI poate dura secunde, deci rulează înainte de orice acces la baza de date
    // și nu ține ocupată o conexiune.
    public CommentResponse createComment(UUID postId, CreateCommentRequest request) {
        String formattedContent = formattedComment(request.content());
        // Cine nu poate comenta aici (altă facultate) e refuzat înainte să consume un apel AI.
        transactionTemplate.executeWithoutResult(status ->
                permissionService.requireParticipation(requireCurrentAccount(), findPost(postId).getSubreddit()));
        String censoredContent = aiService.censorText(formattedContent);

        CommentResponse created = transactionTemplate.execute(status -> {
            Account author = requireCurrentAccount();
            Post post = findPost(postId);
            if (post.isDeleted() || !post.isPublished()) {
                throw new IllegalArgumentException("Comments cannot be added to a deleted or removed post");
            }

            Comment comment = new Comment(censoredContent, author, post);
            if (request.parentId() == null) {
                post.addComment(comment);
            } else {
                Comment parent = commentRepository.findByIdAndPost_Id(request.parentId(), postId)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Parent comment not found on post: " + request.parentId()));
                if (parent.isDeleted() || !parent.isPublished()) {
                    throw new IllegalArgumentException("Replies cannot be added to a deleted or removed comment");
                }
                if (level(parent) >= MAX_COMMENT_LEVEL) {
                    throw new IllegalArgumentException("Replies can only go " + MAX_COMMENT_LEVEL + " levels deep");
                }
                parent.addReply(comment);
            }

            Comment saved = commentRepository.save(comment);
            voteRepository.save(new CommentVote(saved, author, CommentVote.UPVOTE));
            LOGGER.info("Comment created with ID: {} on post: {} by: {}",
                    saved.getId(), postId, author.getUsername());
            return toResponse(saved, author);
        });
        // După commit: o notificare care nu se poate scrie nu strică un comentariu deja salvat.
        notificationService.commentCreated(created.id());
        return created;
    }

    // Fără @Transactional: autorul se verifică înaintea AI-ului (un străin nu consumă apeluri AI), iar
    // comentariul se recitește în tranzacția de scriere, după cenzură.
    public CommentResponse updateComment(UUID commentId, UpdateCommentRequest request) {
        transactionTemplate.executeWithoutResult(status -> {
            Account account = requireCurrentAccount();
            permissionService.requireActive(account);
            findOwnComment(commentId, account);
        });
        String censoredContent = censoredComment(request.content());

        return transactionTemplate.execute(status -> {
            Account currentAccount = requireCurrentAccount();
            Comment comment = findOwnComment(commentId, currentAccount);
            comment.editContent(censoredContent);
            Comment saved = commentRepository.save(comment);
            LOGGER.info("Comment updated with ID: {}", saved.getId());
            return toResponse(saved, currentAccount);
        });
    }

    private String censoredComment(String content) {
        return aiService.censorText(formattedComment(content));
    }

    // Fără AI și fără baza de date: un text prea lung e refuzat înainte de orice altceva.
    private String formattedComment(String content) {
        // Filtrul înaintea formatării: /b{...} transformă literele în alte caractere, pe care filtrul nu le mai vede.
        String formattedContent = TextFormatterUtil.formatText(contentFilterService.sanitize(content.trim()));
        TextFormatterUtil.requireMaxLength(formattedContent, MAX_COMMENT_LENGTH, "Comment");
        return formattedContent;
    }

    private Comment findOwnComment(UUID commentId, Account account) {
        Comment comment = findComment(commentId);
        if (comment.isDeleted()) {
            throw new IllegalArgumentException("Cannot update a deleted comment");
        }
        if (!comment.isPublished()) {
            throw new IllegalArgumentException("A moderator hid or removed this comment, so it cannot be edited");
        }
        if (!comment.isAuthoredBy(account)) {
            LOGGER.warn("Unauthorized comment update for ID: {} by account ID: {}",
                    commentId, account.getId());
            throw new ForbiddenException("Only the comment author can update it");
        }
        return comment;
    }

    /** Doar autorul; un moderator scoate comentariul (ModerationService, cu motiv), nu-l șterge. */
    @Transactional
    public void deleteComment(UUID commentId) {
        Account currentAccount = requireCurrentAccount();
        Comment comment = findComment(commentId);
        if (!comment.isAuthoredBy(currentAccount)) {
            LOGGER.warn("Unauthorized comment deletion for ID: {} by account ID: {}",
                    commentId, currentAccount.getId());
            throw new ForbiddenException("Only the comment author can delete it. Moderators remove comments instead.");
        }
        if (!comment.isDeleted()) {
            comment.softDelete();
            commentRepository.save(comment);
        }
        LOGGER.info("Comment deleted with ID: {} by account ID: {}", commentId, currentAccount.getId());
    }

    @Transactional
    public VoteResponse vote(UUID commentId, VoteRequest request) {
        Account currentAccount = requireCurrentAccount();
        Comment comment = findComment(commentId);
        if (comment.isDeleted() || !comment.isPublished()) {
            throw new IllegalArgumentException("Deleted or removed comments cannot be voted on");
        }
        // Ca la postări: doar votul nou se verifică, un vot vechi se poate retrage oricând.
        if (!"none".equals(request.voteType())) {
            permissionService.requireParticipation(currentAccount, comment.getPost().getSubreddit());
        }

        CommentVote existingVote = voteRepository
                .findByComment_IdAndAccount_Id(commentId, currentAccount.getId())
                .orElse(null);
        String userVote = request.voteType();
        switch (userVote) {
            case "up" -> applyCommentVote(comment, currentAccount, existingVote, CommentVote.UPVOTE);
            case "down" -> applyCommentVote(comment, currentAccount, existingVote, CommentVote.DOWNVOTE);
            case "none" -> {
                if (existingVote != null) {
                    voteRepository.delete(existingVote);
                }
            }
            default -> throw new IllegalArgumentException("Vote type must be up, down, or none");
        }

        LOGGER.info("Comment vote set to {} for ID: {} by account ID: {}",
                userVote, commentId, currentAccount.getId());
        return buildVoteResponse(commentId, userVote);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByPostId(UUID postId) {
        if (!postRepository.existsById(postId)) {
            throw new ResourceNotFoundException("Post not found: " + postId);
        }

        List<Comment> comments = commentRepository.findAllByPostIdWithDetails(postId);
        if (comments.isEmpty()) {
            return List.of();
        }

        Account currentUser = currentAccountOrNull();
        List<UUID> commentIds = comments.stream().map(Comment::getId).toList();
        Map<UUID, long[]> voteCounts = loadCommentVoteCounts(commentIds);
        Map<UUID, String> userVotes = loadUserVotes(commentIds, currentUser);

        Map<UUID, List<Comment>> childrenByParentId = new LinkedHashMap<>();
        List<Comment> roots = new ArrayList<>();
        for (Comment comment : comments) {
            Comment parent = comment.getParentComment();
            if (parent == null) {
                roots.add(comment);
            } else {
                childrenByParentId
                        .computeIfAbsent(parent.getId(), id -> new ArrayList<>())
                        .add(comment);
            }
        }

        return roots.stream()
                .map(comment -> toResponse(comment, childrenByParentId, voteCounts, userVotes, currentUser))
                .toList();
    }

    private void applyCommentVote(Comment comment, Account account, CommentVote existingVote, short voteType) {
        if (existingVote == null || existingVote.getVoteType() != voteType) {
            voteRepository.upsertVote(account.getId(), comment.getId(), voteType);
        }
    }

    private VoteResponse buildVoteResponse(UUID commentId, String userVote) {
        long upvotes = 0L;
        long downvotes = 0L;
        for (Object[] row : voteRepository.countGroupedByCommentId(commentId)) {
            short type = ((Number) row[0]).shortValue();
            long count = ((Number) row[1]).longValue();
            if (type == CommentVote.UPVOTE) {
                upvotes = count;
            } else if (type == CommentVote.DOWNVOTE) {
                downvotes = count;
            }
        }
        return new VoteResponse(upvotes, downvotes, upvotes - downvotes, userVote);
    }

    private Comment findComment(UUID commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
    }

    private Account requireCurrentAccount() {
        Account account = currentAccountOrNull();
        if (account == null) {
            throw new AuthenticationCredentialsNotFoundException("Authentication is required");
        }
        return account;
    }

    private Account currentAccountOrNull() {
        String username = authenticationService.currentUsernameOrNull();
        if (username == null) {
            return null;
        }
        return accountRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException(
                        "Authenticated account no longer exists"));
    }

    private Post findPost(UUID postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + postId));
    }

    /** Nivelul comentariului (1 = de sus); urcă cel mult până la limită, deci face cel mult MAX_COMMENT_LEVEL citiri. */
    private static int level(Comment comment) {
        int level = 1;
        for (Comment parent = comment.getParentComment();
             parent != null && level < MAX_COMMENT_LEVEL;
             parent = parent.getParentComment()) {
            level++;
        }
        return level;
    }

    // Fără răspunsuri: după creare sau editare pagina reîncarcă oricum tot firul.
    private CommentResponse toResponse(Comment comment, Account currentUser) {
        String userVote = voteRepository
                .findByComment_IdAndAccount_Id(comment.getId(), currentUser.getId())
                .map(vote -> vote.isUpvote() ? "up" : "down")
                .orElse("none");
        VoteResponse votes = buildVoteResponse(comment.getId(), userVote);
        // Creat sau editat chiar acum de autor, deci publicat și vizibil.
        return buildCommentResponse(comment, votes.upvotes(), votes.downvotes(), userVote, List.of(), true);
    }

    private CommentResponse toResponse(
            Comment comment,
            Map<UUID, List<Comment>> childrenByParentId,
            Map<UUID, long[]> voteCounts,
            Map<UUID, String> userVotes,
            Account viewer) {
        long[] counts = voteCounts.getOrDefault(comment.getId(), new long[]{0L, 0L});
        List<CommentResponse> replies = childrenByParentId
                .getOrDefault(comment.getId(), List.of())
                .stream()
                .map(reply -> toResponse(reply, childrenByParentId, voteCounts, userVotes, viewer))
                .toList();
        return buildCommentResponse(
                comment,
                counts[0],
                counts[1],
                userVotes.get(comment.getId()),
                replies,
                comment.isPublished() || permissionService.canSee(viewer, comment));
    }

    private CommentResponse buildCommentResponse(
            Comment comment,
            long upvotes,
            long downvotes,
            String userVote,
            List<CommentResponse> replies,
            boolean visible) {

        // Șters de autor sau scos de un moderator: locul rămâne, pentru răspunsuri.
        String placeholder = comment.isDeleted() ? "[deleted]" : visible ? null : "[removed]";
        String content = placeholder != null ? placeholder : comment.getContent();

        String authorName = "unknown";

        if (placeholder != null) {
            authorName = placeholder;
        } else if (comment.getAuthor() != null) {
            authorName = comment.getAuthor().isDeleted() ? "[deleted]" : comment.getAuthor().getUsername();
        }

        return new CommentResponse(
                comment.getId(),
                comment.getPost().getId(),
                comment.getParentComment() == null ? null : comment.getParentComment().getId(),
                content,
                authorName,
                upvotes,
                downvotes,
                upvotes - downvotes,
                userVote,
                comment.getCreatedAt(),
                comment.getUpdatedAt(),
                comment.isDeleted(),
                replies,
                visible ? comment.getStatus() : ContentStatus.REMOVED
        );
    }

    private Map<UUID, long[]> loadCommentVoteCounts(Collection<UUID> commentIds) {
        Map<UUID, long[]> counts = new HashMap<>();
        for (Object[] row : voteRepository.countGroupedByCommentIds(commentIds)) {
            UUID commentId = (UUID) row[0];
            short voteType = ((Number) row[1]).shortValue();
            long count = ((Number) row[2]).longValue();
            long[] bucket = counts.computeIfAbsent(commentId, id -> new long[]{0L, 0L});
            if (voteType == CommentVote.UPVOTE) {
                bucket[0] = count;
            } else if (voteType == CommentVote.DOWNVOTE) {
                bucket[1] = count;
            }
        }
        return counts;
    }

    private Map<UUID, String> loadUserVotes(Collection<UUID> commentIds, Account currentUser) {
        Map<UUID, String> userVotes = new HashMap<>();
        if (currentUser == null) {
            return userVotes;
        }

        for (Object[] row : voteRepository.findVoteTypesByCommentIdsAndAccountId(
                commentIds, currentUser.getId())) {
            UUID commentId = (UUID) row[0];
            short voteType = ((Number) row[1]).shortValue();
            userVotes.put(commentId, voteType == CommentVote.UPVOTE ? "up" : "down");
        }

        for (UUID commentId : commentIds) {
            userVotes.putIfAbsent(commentId, "none");
        }
        return userVotes;
    }
}
