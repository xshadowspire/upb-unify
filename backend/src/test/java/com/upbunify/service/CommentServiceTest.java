package com.upbunify.service;

import com.upbunify.dto.*;
import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.CommentVote;
import com.upbunify.model.Post;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.VoteRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Contains a set of unit tests for each method in CommentService.
 */
@ExtendWith(MockitoExtension.class)
public class CommentServiceTest {
    @InjectMocks
    private CommentService commentService;

    // AI dezactivat (app.ai.provider lipsește): textul trece neschimbat.
    @Spy
    private AiService aiService = new AiService();
    // Serviciul real: citește utilizatorul din SecurityContextHolder, pe care testele îl setează.
    @Spy
    private AuthenticationService authenticationService = new AuthenticationService(null);
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private VoteRepository voteRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PermissionService permissionService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private FastContentFilterService contentFilterService;
    @Mock
    private SecurityContext securityContext;
    @Mock
    private Authentication authentication;
    // Un mock ajunge: TransactionTemplate rulează callback-ul, iar commit-ul nu face nimic.
    @Mock
    private PlatformTransactionManager transactionManager;
    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Create a valid comment without a parent comment.
     * Expected result: returns the CommentResponse with fields corresponding to mockComment with no errors.
     */
    @Test
    public void testCreateComment_parentIsNull() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        Comment mockComment = new Comment();
        mockComment.setId(UUID.randomUUID());
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(null);
        mockComment.setAuthor(mockAccount);

        CreateCommentRequest mockRequest = new CreateCommentRequest(
                "Test comment",
                null
        );

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(postRepository.findById(mockPost.getId())).thenReturn(Optional.of(mockPost));
        when(commentRepository.save(any(Comment.class))).thenReturn(mockComment);
        when(contentFilterService.sanitize(anyString())).thenReturn("Test comment");

        CommentResponse createdComment = commentService.createComment(mockPost.getId(), mockRequest);

        assertNotNull(createdComment);
        assertEquals(mockComment.getId(), createdComment.id());
        assertEquals("Test comment", createdComment.content());
        assertEquals(mockPost.getId(), createdComment.postId());
        assertNull(createdComment.parentId());
        assertEquals("test_user", createdComment.author());
    }

    /**
     * Create a valid comment with a parent comment.
     * Expected result: returns the CommentResponse with fields corresponding to mockComment with no errors.
     */
    @Test
    public void testCreateComment_parentIsNotNull() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        Comment mockParent = new Comment();
        mockParent.setId(UUID.randomUUID());
        mockParent.setContent("Test parent comment");
        mockParent.setPost(mockPost);
        mockParent.setParentComment(null);
        mockParent.setAuthor(mockAccount);

        Comment mockComment = new Comment();
        mockComment.setId(UUID.randomUUID());
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(mockParent);
        mockComment.setAuthor(mockAccount);

        CreateCommentRequest mockRequest = new CreateCommentRequest(
                "Test comment",
                null
        );

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(postRepository.findById(mockPost.getId())).thenReturn(Optional.of(mockPost));
        when(commentRepository.save(any(Comment.class))).thenReturn(mockComment);
        when(contentFilterService.sanitize(anyString())).thenReturn("Test comment");

        CommentResponse createdComment = commentService.createComment(mockPost.getId(), mockRequest);

        assertNotNull(createdComment);
        assertEquals(mockComment.getId(), createdComment.id());
        assertEquals("Test comment", createdComment.content());
        assertEquals(mockPost.getId(), createdComment.postId());
        assertEquals(mockParent.getId(), createdComment.parentId());
        assertEquals("test_user", createdComment.author());
    }

    /**
     * Update an existing comment.
     * Expected result: returns the CommentResponse with fields corresponding to mockRequest with no errors.
     */
    @Test
    public void testUpdateComment() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        Comment mockComment = new Comment();
        mockComment.setId(UUID.randomUUID());
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(null);
        mockComment.setAuthor(mockAccount);

        UpdateCommentRequest mockRequest = new UpdateCommentRequest(
                "New content"
        );

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(commentRepository.findById(mockComment.getId())).thenReturn(Optional.of(mockComment));
        when(contentFilterService.sanitize(anyString())).thenReturn("New content");
        when(commentRepository.save(any(Comment.class))).thenReturn(mockComment);

        CommentResponse updatedComment = commentService.updateComment(mockComment.getId(), mockRequest);

        assertNotNull(updatedComment);
        assertEquals(mockComment.getId(), updatedComment.id());
        assertEquals("New content", updatedComment.content());
        assertEquals("test_user", updatedComment.author());
    }

    /**
     * Update an existing comment.
     * Expected result: comment deleted with no errors.
     */
    @Test
    public void testDeleteComment() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        Comment mockComment = new Comment();
        mockComment.setId(UUID.randomUUID());
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(null);
        mockComment.setAuthor(mockAccount);

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(commentRepository.findById(mockComment.getId())).thenReturn(Optional.of(mockComment));
        when(commentRepository.save(any(Comment.class))).thenReturn(mockComment);

        commentService.deleteComment(mockComment.getId());

        assertTrue(mockComment.isDeleted());
    }

    /**
     * Leave a vote on an existing comment.
     * Expected result: returns the VoteResponse with fields corresponding to mockVote with no errors.
     */
    @Test
    public void testVote() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        Comment mockComment = new Comment();
        mockComment.setId(UUID.randomUUID());
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(null);
        mockComment.setAuthor(mockAccount);

        VoteRequest mockRequest = new VoteRequest(
                "up"
        );

        CommentVote mockVote = new CommentVote();
        mockVote.setAccount(mockAccount);
        mockVote.setComment(mockComment);
        mockVote.setVoteType((short) 1);

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(commentRepository.findById(mockComment.getId())).thenReturn(Optional.of(mockComment));
        when(voteRepository.findByComment_IdAndAccount_Id(mockComment.getId(), mockAccount.getId())).thenReturn(Optional.of(mockVote));

        VoteResponse response = commentService.vote(mockComment.getId(), mockRequest);

        assertNotNull(response);
        assertEquals("up", response.userVote());
    }

    /**
     * Get comments by post ID.
     * Expected result: returns a list that contains the CommentResponse object with fields corresponding to mockComment with no errors.
     */
    @Test
    public void testGetCommentsByPostId() {
        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        UUID postId = UUID.randomUUID();

        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("Test post");
        mockPost.setAuthor(mockAccount);

        UUID commentId = UUID.randomUUID();

        Comment mockComment = new Comment();
        mockComment.setId(commentId);
        mockComment.setContent("Test comment");
        mockComment.setPost(mockPost);
        mockComment.setParentComment(null);
        mockComment.setAuthor(mockAccount);

        List<Comment> mockList = new ArrayList<>();
        mockList.add(mockComment);

        when(postRepository.existsById(postId)).thenReturn(true);
        when(commentRepository.findAllByPostIdWithDetails(postId)).thenReturn(mockList);

        List<CommentResponse> responseList = commentService.getCommentsByPostId(postId);
        CommentResponse response = responseList.get(0);

        assertEquals("Test comment", response.content());
    }

    /**
     * Comment on a soft-deleted post.
     * Expected result: IllegalArgumentException, and nothing is saved.
     */
    @Test
    public void testCreateComment_deletedPostIsRejected() {
        Post deletedPost = authenticatedUserAndPost();
        deletedPost.softDelete();

        assertThrows(IllegalArgumentException.class, () -> commentService.createComment(
                deletedPost.getId(), new CreateCommentRequest("Test comment", null)));
        verifyNoInteractions(commentRepository, notificationService);
    }

    /**
     * Comment that fits the 1000-character limit but not after formatting (strikethrough doubles it).
     * Expected result: IllegalArgumentException, and nothing is saved.
     */
    @Test
    public void testCreateComment_tooLongAfterFormattingIsRejected() {
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(IllegalArgumentException.class, () -> commentService.createComment(
                UUID.randomUUID(), new CreateCommentRequest("/s{" + "a".repeat(990) + "}", null)));
        // Lungimea se verifică înaintea oricărui acces la baza de date.
        verifyNoInteractions(commentRepository, transactionManager);
    }

    /**
     * Create a comment while the AI censor may be slow.
     * Expected result: the AI runs before the database transaction opens, so it never holds a connection.
     */
    @Test
    public void testCreateComment_aiRunsBeforeTheTransaction() {
        Post post = authenticatedUserAndPost();
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(commentRepository.save(any(Comment.class))).thenAnswer(invocation -> {
            Comment comment = invocation.getArgument(0);
            comment.setId(UUID.randomUUID());
            return comment;
        });

        commentService.createComment(post.getId(), new CreateCommentRequest("Test comment", null));

        InOrder order = inOrder(aiService, transactionManager, notificationService);
        order.verify(aiService).censorText("Test comment");
        order.verify(transactionManager).getTransaction(any());
        // Notificarea vine după commit: dacă ea cade, comentariul e deja salvat.
        order.verify(transactionManager, atLeastOnce()).commit(any());
        order.verify(notificationService).commentCreated(any(UUID.class));
    }

    /**
     * Comment that uses the /b{...} formatting.
     * Expected result: the word filter gets the raw text; after formatting the letters are other Unicode characters it cannot read.
     */
    @Test
    public void testCreateComment_filterSeesTheRawText() {
        Post post = authenticatedUserAndPost();
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(commentRepository.save(any(Comment.class))).thenAnswer(invocation -> {
            Comment comment = invocation.getArgument(0);
            comment.setId(UUID.randomUUID());
            return comment;
        });

        commentService.createComment(post.getId(), new CreateCommentRequest("/b{Test} comment", null));

        verify(contentFilterService).sanitize("/b{Test} comment");
    }

    /**
     * Reply to a comment that is already on the last allowed level.
     * Expected result: IllegalArgumentException, and nothing is saved.
     */
    @Test
    public void testCreateComment_replyBelowTheLastLevelIsRejected() {
        Post post = authenticatedUserAndPost();
        Comment deepest = null;
        for (int level = 1; level <= CommentService.MAX_COMMENT_LEVEL; level++) {
            deepest = comment(post, deepest);
        }
        UUID deepestId = deepest.getId();
        when(commentRepository.findByIdAndPost_Id(deepestId, post.getId())).thenReturn(Optional.of(deepest));
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(IllegalArgumentException.class, () -> commentService.createComment(
                post.getId(), new CreateCommentRequest("Test reply", deepestId)));
        verify(commentRepository, never()).save(any());
    }

    /**
     * A comment, a reply to it and a reply to the reply.
     * Expected result: one top-level comment, with each reply nested under its parent.
     */
    @Test
    public void testGetCommentsByPostId_nestsRepliesUnderTheirParents() {
        Post post = new Post();
        post.setId(UUID.randomUUID());
        Comment root = comment(post, null);
        Comment reply = comment(post, root);
        Comment replyToReply = comment(post, reply);
        when(postRepository.existsById(post.getId())).thenReturn(true);
        when(commentRepository.findAllByPostIdWithDetails(post.getId())).thenReturn(List.of(root, reply, replyToReply));

        List<CommentResponse> roots = commentService.getCommentsByPostId(post.getId());

        assertEquals(1, roots.size());
        CommentResponse first = roots.get(0).replies().get(0);
        assertEquals(reply.getId(), first.id());
        assertEquals(replyToReply.getId(), first.replies().get(0).id());
        assertTrue(first.replies().get(0).replies().isEmpty());
    }

    private static Comment comment(Post post, Comment parent) {
        Account author = new Account();
        author.setUsername("test_user");
        Comment comment = new Comment();
        comment.setId(UUID.randomUUID());
        comment.setContent("Test comment");
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setParentComment(parent);
        return comment;
    }

    private Post authenticatedUserAndPost() {
        SecurityContextHolder.setContext(securityContext);
        Account account = new Account();
        account.setUsername("test_user");
        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setAuthor(account);

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");
        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(account));
        when(postRepository.findById(post.getId())).thenReturn(Optional.of(post));
        return post;
    }
}
