package com.upbunify.service;

import com.upbunify.dto.OptimizedImageResult;
import com.upbunify.dto.PostDto;
import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.model.Account;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.MaterialKind;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
import com.upbunify.model.PostVote;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.*;
import com.upbunify.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.*;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Contains a set of unit tests for each method in PostService.
 */
@ExtendWith(MockitoExtension.class)
public class PostServiceTest {
    @InjectMocks
    private PostService postService;

    // AI dezactivat (app.ai.provider lipsește): textul trece neschimbat, fără rezumat.
    @Spy
    private AiService aiService = new AiService();
    @Mock
    private PostRepository postRepository;
    @Mock
    private SubredditRepository subredditRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PermissionService permissionService;
    @Mock
    private AttachmentService attachmentService;
    @Mock
    private PostVoteRepository postVoteRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private FastContentFilterService contentFilterService;
    @Mock
    private ImageUploadService imageUploadService;
    @Mock
    private ImageOptimizationService imageOptimizationService;
    @Mock
    private ImageEditService imageEditService;
    @Mock
    private Executor imageThreadPool;
    // Un mock ajunge: TransactionTemplate rulează callback-ul, iar commit-ul nu face nimic.
    @Mock
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void runImageCompressionInline() {
        lenient().doAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).when(imageThreadPool).execute(any(Runnable.class));
    }

    /**
     * Create a valid post.
     * Expected result: returns mockPost with no errors.
     */
    @Test
    public void testCreatePost() {
        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        Post mockPost = new Post();
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");
        mockPost.setAuthor(mockAccount);
        mockPost.setSubreddit(mockSubreddit);

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));
        when(postRepository.save(any(Post.class))).thenReturn(mockPost);

        Post createdPost = postService.createPost(
                "Test post",
                "This post is for testing",
                "test_user",
                "test_sub",
                null,
                null,
                PostType.DISCUSSION,
                null,
                null
        );

        assertEquals(mockPost, createdPost);
        verifyNoInteractions(imageUploadService);
    }

    /**
     * Create a post with an image.
     * Expected result: compression and S3 upload complete before the post is persisted,
     * so the returned entity already contains the public image URL.
     */
    @Test
    public void testCreatePost_ReturnsPopulatedImageUrl() {
        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        byte[] imageBytes = new byte[]{1, 2, 3, 4};
        MockMultipartFile image = new MockMultipartFile(
                "image", "photo.jpg", "image/jpeg", imageBytes);
        OptimizedImageResult optimizedImage = new OptimizedImageResult(imageBytes, imageBytes.length, "image/jpeg");
        String imageUrl = "https://bucket.s3.eu-central-1.amazonaws.com/images/photo.jpg";

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));
        when(imageOptimizationService.downscaleForFiltering(image)).thenReturn(imageBytes);
        when(imageEditService.applyFilter(imageBytes, 2)).thenReturn(imageBytes);
        when(imageOptimizationService.optimize(imageBytes, "image/jpeg", imageBytes.length)).thenReturn(optimizedImage);
        when(imageUploadService.upload(any(), eq((long) imageBytes.length), eq("image/jpeg"), eq(".jpg")))
                .thenReturn(imageUrl);
        when(postRepository.save(any(Post.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Post createdPost = postService.createPost(
                "Test post",
                "This post is for testing",
                "test_user",
                "test_sub",
                image,
                2,
                PostType.DISCUSSION,
                null,
                null
        );

        assertEquals(imageUrl, createdPost.getImageUrl());
        verify(imageOptimizationService).validateUpload(image);
        verify(imageOptimizationService).downscaleForFiltering(image);
        verify(imageEditService).applyFilter(imageBytes, 2);
        verify(imageOptimizationService).optimize(imageBytes, "image/jpeg", imageBytes.length);
        ArgumentCaptor<Post> savedPost = ArgumentCaptor.forClass(Post.class);
        verify(postRepository).save(savedPost.capture());
        assertEquals(imageUrl, savedPost.getValue().getImageUrl());
    }

    /**
     * Create a post with an image when S3 upload fails.
     * Expected result: a descriptive error is thrown and the post is not persisted.
     */
    @Test
    public void testCreatePost_ImageUploadFailureDoesNotPersistPost() {
        byte[] imageBytes = new byte[]{1, 2, 3, 4};
        MockMultipartFile image = new MockMultipartFile(
                "image", "photo.jpg", "image/jpeg", imageBytes);
        OptimizedImageResult optimizedImage = new OptimizedImageResult(imageBytes, imageBytes.length, "image/jpeg");

        // Comunitatea și contul se verifică înaintea pozei (PermissionService); postarea nu se mai salvează.
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(new Subreddit()));
        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(new Account()));
        when(imageOptimizationService.downscaleForFiltering(image)).thenReturn(imageBytes);
        when(imageOptimizationService.optimize(imageBytes, "image/jpeg", imageBytes.length)).thenReturn(optimizedImage);
        when(imageUploadService.upload(any(), eq((long) imageBytes.length), eq("image/jpeg"), eq(".jpg")))
                .thenThrow(new RuntimeException("S3 unavailable"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                postService.createPost(
                        "Test post",
                        "This post is for testing",
                        "test_user",
                        "test_sub",
                        image,
                        null,
                        PostType.DISCUSSION,
                        null,
                        null
                ));

        assertEquals("Image upload failed. Please try again.", exception.getMessage());
        verifyNoInteractions(postRepository);
    }

    /**
     * Create a post with an image when the community is deleted while the image uploads.
     * Expected result: the save fails and the uploaded image is deleted, so it does not stay public with no post.
     */
    @Test
    public void testCreatePost_SaveFailureDeletesUploadedImage() {
        byte[] imageBytes = new byte[]{1, 2, 3, 4};
        MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", imageBytes);
        String imageUrl = "https://cdn.example/images/photo.jpg";

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(new Account()));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(new Subreddit()), Optional.empty());
        when(imageOptimizationService.downscaleForFiltering(image)).thenReturn(imageBytes);
        when(imageOptimizationService.optimize(imageBytes, "image/jpeg", imageBytes.length))
                .thenReturn(new OptimizedImageResult(imageBytes, imageBytes.length, "image/jpeg"));
        when(imageUploadService.upload(any(), eq((long) imageBytes.length), eq("image/jpeg"), eq(".jpg")))
                .thenReturn(imageUrl);

        assertThrows(IllegalArgumentException.class,
                () -> postService.createPost("Test post", "content", "test_user", "test_sub", image, null, PostType.DISCUSSION, null, null));
        verify(imageUploadService).delete(imageUrl);
        verify(postRepository, never()).save(any(Post.class));
    }

    /**
     * Create a post with an image in a community that does not exist.
     * Expected result: rejected before the image is processed or stored, so no orphan file is left in storage.
     */
    @Test
    public void testCreatePost_UnknownCommunityStopsBeforeTheImage() {
        MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3, 4});

        assertThrows(IllegalArgumentException.class,
                () -> postService.createPost("Test post", "content", "test_user", "missing_sub", image, null, PostType.DISCUSSION, null, null));
        verifyNoInteractions(imageOptimizationService, imageUploadService, aiService);
    }

    /**
     * Get post by ID.
     * Expected result: returns mockPost with no errors.
     */
    @Test
    public void testGetPostById() {
        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");

        when(postRepository.findByIdWithAuthorAndSubreddit(mockPost.getId())).thenReturn(Optional.of(mockPost));

        Post retrievedPost = postService.getPostById(mockPost.getId());

        assertEquals(mockPost, retrievedPost);
    }

    /**
     * First feed page when more posts exist than the limit.
     * Expected result: limit items plus a cursor; the next call asks for posts after the last item.
     */
    @Test
    public void testGetFeedPage_CursorContinuesAfterLastItem() {
        List<Post> found = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Post post = new Post();
            post.setId(UUID.randomUUID());
            post.setTitle("Post " + i);
            post.setContent("content");
            post.setCreatedAt(Instant.parse("2026-12-01T10:00:00Z").minusSeconds(i));
            found.add(post);
        }
        when(postRepository.findFeedPage(any(), any(), any())).thenReturn(found);

        PageResponse<PostDto.PostResponse> first = postService.getFeedPage(null, null, 2, null);

        assertEquals(2, first.items().size());
        assertNotNull(first.nextCursor());

        postService.getFeedPage(null, first.nextCursor(), 2, null);
        verify(postRepository).findFeedPage(eq(found.get(1).getCreatedAt()), eq(found.get(1).getId()), any());
    }

    /**
     * Community feed asking for a huge page.
     * Expected result: the community query runs with the capped size (plus one to detect a next page).
     */
    @Test
    public void testGetFeedPage_CommunityFeedCapsPageSize() {
        PageResponse<PostDto.PostResponse> page = postService.getFeedPage("test_sub", null, 500, null);

        assertTrue(page.items().isEmpty());
        assertNull(page.nextCursor());
        verify(postRepository).findSubredditFeedPage(
                eq("test_sub"), any(), any(), any(), eq(PageRequest.of(0, PostService.MAX_PAGE_SIZE + 1)));
    }

    /**
     * Feed with a cursor the API never produced.
     * Expected result: IllegalArgumentException (400), not a server error.
     */
    @Test
    public void testGetFeedPage_RejectsBrokenCursor() {
        assertThrows(IllegalArgumentException.class,
                () -> postService.getFeedPage(null, "not-a-cursor", 20, null));
    }

    /**
     * Update an existing post.
     * Expected result: mockPost updated with no errors.
     */
    @Test
    public void testUpdatePost() {
        UpdatePostRequest mockRequest = new UpdatePostRequest();
        mockRequest.setTitle("New title");
        mockRequest.setContent("New content");

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");
        mockPost.setAuthor(mockAccount);
        mockPost.setSubreddit(mockSubreddit);

        when(postRepository.findByIdWithAuthorAndSubreddit(mockPost.getId())).thenReturn(Optional.of(mockPost));
        when(postRepository.save(any(Post.class))).thenReturn(mockPost);
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        Post editedPost = postService.updatePost(mockPost.getId(), mockRequest, "test_user");

        assertEquals("New title", editedPost.getTitle());
        assertEquals("New content", editedPost.getContent());
    }

    /**
     * Update only the content of a post.
     * Expected result: the title is left unchanged (it used to be overwritten with null).
     */
    @Test
    public void testUpdatePostContentOnlyKeepsTitle() {
        Account author = new Account();
        author.setUsername("test_user");
        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setTitle("Original title");
        post.setContent("Old content");
        post.setAuthor(author);
        UpdatePostRequest request = new UpdatePostRequest();
        request.setContent("New content");

        when(postRepository.findByIdWithAuthorAndSubreddit(post.getId())).thenReturn(Optional.of(post));
        when(postRepository.save(any(Post.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        Post editedPost = postService.updatePost(post.getId(), request, "test_user");

        assertEquals("Original title", editedPost.getTitle());
        assertEquals("New content", editedPost.getContent());
    }

    /**
     * Someone else tries to edit a post.
     * Expected result: 403 before any AI call or database transaction, so a stranger cannot spend AI calls.
     */
    @Test
    public void testUpdatePost_strangerIsRejectedBeforeTheAi() {
        Account author = new Account();
        author.setUsername("test_user");
        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setAuthor(author);
        UpdatePostRequest request = new UpdatePostRequest();
        request.setTitle("Hijacked title");

        when(postRepository.findByIdWithAuthorAndSubreddit(post.getId())).thenReturn(Optional.of(post));

        assertThrows(ForbiddenException.class, () -> postService.updatePost(post.getId(), request, "intruder"));
        verify(aiService, never()).censorText(anyString());
        verifyNoInteractions(transactionManager);
    }

    /**
     * The author tries to edit a post they already deleted.
     * Expected result: IllegalArgumentException (400) and nothing is written, like for deleted comments.
     */
    @Test
    public void testUpdatePost_deletedPostIsRejected() {
        Account author = new Account();
        author.setUsername("test_user");
        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setAuthor(author);
        post.softDelete();
        UpdatePostRequest request = new UpdatePostRequest();
        request.setTitle("New title");

        when(postRepository.findByIdWithAuthorAndSubreddit(post.getId())).thenReturn(Optional.of(post));

        assertThrows(IllegalArgumentException.class, () -> postService.updatePost(post.getId(), request, "test_user"));
        verifyNoInteractions(transactionManager);
    }

    /**
     * A student who is not a moderator posts an announcement.
     * Expected result: ForbiddenException before any image work or database write.
     */
    @Test
    public void testCreatePost_AnnouncementNeedsAModerator() {
        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(new Account()));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(new Subreddit()));

        assertThrows(ForbiddenException.class, () -> postService.createPost(
                "Exam moved", "content", "test_user", "test_sub", null, null, PostType.ANNOUNCEMENT, null, null));
        verify(postRepository, never()).save(any(Post.class));
    }

    /**
     * A material with 6 different files.
     * Expected result: IllegalArgumentException (400) before the database is touched.
     */
    @Test
    public void testCreatePost_MaterialHasAtMostFiveFiles() {
        MaterialDetails lab = new MaterialDetails("PL", (short) 1, (short) 1, MaterialKind.LAB);
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        List<UUID> six = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> postService.createPost(
                "Lab 3 notes", "content", "test_user", "test_sub", null, null, PostType.MATERIAL, lab, six));

        assertEquals("A material can have at most 5 files", refused.getMessage());
        verify(postRepository, never()).save(any(Post.class));
    }

    /**
     * A material without its semester, and one with a year that does not exist.
     * Expected result: IllegalArgumentException (400) before the database is touched.
     */
    @Test
    public void testCreatePost_MaterialNeedsValidDetails() {
        MaterialDetails noSemester = new MaterialDetails("PL", (short) 1, null, MaterialKind.LAB);
        MaterialDetails badYear = new MaterialDetails("PL", (short) 9, (short) 1, MaterialKind.LAB);
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(IllegalArgumentException.class, () -> postService.createPost(
                "Lab 3 notes", "content", "test_user", "test_sub", null, null, PostType.MATERIAL, noSemester, null));
        assertThrows(IllegalArgumentException.class, () -> postService.createPost(
                "Lab 3 notes", "content", "test_user", "test_sub", null, null, PostType.MATERIAL, badYear, null));
        verifyNoInteractions(postRepository, subredditRepository);
    }

    /**
     * Create a post whose title fits 150 characters but not after formatting (strikethrough doubles it).
     * Expected result: IllegalArgumentException before any image upload or database write.
     */
    @Test
    public void testCreatePostRejectsTitleTooLongAfterFormatting() {
        String title = "/s{" + "a".repeat(100) + "}";
        when(contentFilterService.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(IllegalArgumentException.class,
                () -> postService.createPost(title, "content", "test_user", "test_sub", null, null, PostType.DISCUSSION, null, null));
        verifyNoInteractions(postRepository, imageUploadService);
    }

    /**
     * Delete an existing post.
     * Expected result: mockPost deleted with no errors.
     */
    @Test
    public void testDeletePost() {
        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");
        mockPost.setAuthor(mockAccount);
        mockPost.setImageUrl("https://cdn.example/images/a.jpg");
        Subreddit subreddit = new Subreddit();
        subreddit.setId(UUID.randomUUID());
        mockPost.setSubreddit(subreddit);

        when(postRepository.findById(mockPost.getId())).thenReturn(Optional.of(mockPost));
        when(postRepository.softDeleteIfLive(eq(mockPost.getId()), any(Instant.class))).thenReturn(1);

        postService.deletePost(mockPost.getId(), "test_user");

        // Contorul comunității scade, altfel comunitatea nu mai poate fi ștearsă niciodată.
        verify(subredditRepository).changePostCount(subreddit.getId(), -1);
        // Poza nu mai e afișată nicăieri, deci nu rămâne publică în bucket.
        verify(imageUploadService).delete("https://cdn.example/images/a.jpg");

        // A doua ștergere (alt tab, în același moment) nu mai găsește postarea vizibilă: nu scade încă o dată.
        when(postRepository.softDeleteIfLive(eq(mockPost.getId()), any(Instant.class))).thenReturn(0);
        postService.deletePost(mockPost.getId(), "test_user");
        verify(subredditRepository, times(1)).changePostCount(subreddit.getId(), -1);
    }

    /**
     * Convert a list of post to PostResponse objects.
     * Expected result: returns a list that contains the PostResponse with fields corresponding with mockPost.
     */
    @Test
    public void testToPostResponses() {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");

        List<Post> mockList = new ArrayList<>();
        mockList.add(mockPost);

        List<UUID> mockIdList = new ArrayList<>();
        mockIdList.add(postId);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setId(1L);

        when(accountRepository.findByUsername("test_user"))
                .thenReturn(Optional.of(mockAccount));

        Object[] upvoteRow = new Object[] { postId, (short) PostVote.UPVOTE, 3L };
        Object[] downvoteRow = new Object[] { postId, (short) PostVote.DOWNVOTE, 1L };
        Object[] commentRow = new Object[] { postId, 2L };
        List<Object[]> voteCounts = Arrays.asList(upvoteRow, downvoteRow);
        List<Object[]> commentCounts = Collections.singletonList(commentRow);

        when(postVoteRepository.countGroupedByPostIds(mockIdList)).thenReturn(voteCounts);
        when(commentRepository.countGroupedByPostIds(mockIdList)).thenReturn(commentCounts);

        Object[] userVoteRow = new Object[]{ postId, (short) PostVote.UPVOTE };
        List<Object[]> userVotes = Collections.singletonList(userVoteRow);

        when(postVoteRepository.findVoteTypesByPostIdsAndAccountId(mockIdList, 1L))
                .thenReturn(userVotes);

        List<PostDto.PostResponse> responseList = postService.toPostResponses(mockList, "test_user");
        PostDto.PostResponse response = responseList.get(0);

        assertNotNull(response);
        assertEquals("Test post", response.title());
        assertEquals("This post is for testing", response.content());
        assertEquals(3L, response.upvotes());
        assertEquals(1L, response.downvotes());
        assertEquals(2L, response.score());
        assertEquals(2L, response.commentCount());
        assertEquals("up", response.userVote());
    }
}
