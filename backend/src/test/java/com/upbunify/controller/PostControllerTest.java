package com.upbunify.controller;

import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.PostDto;
import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.dto.VoteResponse;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.ContentStatus;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.PostService;
import com.upbunify.service.PostVoteService;
import com.upbunify.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of unit tests for each method in PostController.
 */
@WebMvcTest(PostController.class)
@AutoConfigureMockMvc(addFilters = false)
public class PostControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private PostService postService;
    @MockitoBean
    private PostVoteService postVoteService;
    @MockitoBean
    private AuthenticationService authenticationService;
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;
    @MockitoBean
    private UserDetailsService userDetailsService;

    /**
     * Get all posts.
     * Expected result: returns the mocked list of PostResponse objects with no errors.
     * @throws Exception
     */
    @Test
    public void testGetPosts() throws Exception {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("test post");
        mockPost.setContent("test content");

        List<Post> mockList = new ArrayList<>();
        mockList.add(mockPost);

        PostDto.PostResponse response = new PostDto.PostResponse(
                postId,
                "test post",
                "test content",
                null,
                null,
                "test_user",
                "test_sub",
                1L,
                0L,
                1L,
                0L,
                "up",
                Instant.now().toString(),
                Instant.now().toString(),
                false, "ACS", PostType.DISCUSSION, false, null, List.of(), ContentStatus.PUBLISHED
        );

        List<PostDto.PostResponse> mockResponseList = new ArrayList<>();
        mockResponseList.add(response);

        when(authenticationService.currentUsernameOrNull()).thenReturn("test_user");
        when(postService.getHomeFeed(PostService.FeedScope.ALL, PostService.FeedSort.NEW, null, null, 20, "test_user"))
                .thenReturn(new PageResponse<>(mockResponseList, "next-page"));

        mockMvc.perform(get("/api/v1/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("test post"))
                .andExpect(jsonPath("$.nextCursor").value("next-page"));
    }

    /**
     * Get posts by subreddit name.
     * Expected result: returns the mocked list of PostResponse objects with no errors.
     * @throws Exception
     */
    @Test
    public void testGetSubredditPosts() throws Exception {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("test post");
        mockPost.setContent("test content");

        List<Post> mockList = new ArrayList<>();
        mockList.add(mockPost);

        PostDto.PostResponse response = new PostDto.PostResponse(
                postId,
                "test post",
                "test content",
                null,
                null,
                "test_user",
                "test_sub",
                1L,
                0L,
                1L,
                0L,
                "up",
                Instant.now().toString(),
                Instant.now().toString(),
                false, "ACS", PostType.DISCUSSION, false, null, List.of(), ContentStatus.PUBLISHED
        );

        List<PostDto.PostResponse> mockResponseList = new ArrayList<>();
        mockResponseList.add(response);

        when(authenticationService.currentUsernameOrNull()).thenReturn("test_user");
        when(postService.getCommunityFeed("test_sub", null, 20, "test_user"))
                .thenReturn(new PageResponse<>(mockResponseList, null));

        mockMvc.perform(get("/api/v1/communities/{name}/posts", "test_sub"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("test post"));
    }

    /**
     * Get post by ID.
     * Expected result: returns the mocked PostResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testGetPostById() throws Exception {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("test post");
        mockPost.setContent("test content");

        PostDto.PostResponse response = new PostDto.PostResponse(
                postId,
                "test post",
                "test content",
                null,
                null,
                "test_user",
                "test_sub",
                1L,
                0L,
                1L,
                0L,
                "up",
                Instant.now().toString(),
                Instant.now().toString(),
                false, "ACS", PostType.DISCUSSION, false, null, List.of(), ContentStatus.PUBLISHED
        );

        when(postService.getPostById(postId)).thenReturn(mockPost);
        when(authenticationService.currentUsernameOrNull()).thenReturn("test_user");
        when(postService.toPostResponses(List.of(mockPost), "test_user")).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("test post"));
    }

    /**
     * Create a valid post.
     * Expected result: returns the mocked PostResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testCreatePost() throws Exception {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("test post");
        mockPost.setContent("test content");

        PostDto.PostResponse response = new PostDto.PostResponse(
                postId,
                "test post",
                "test content",
                null,
                null,
                "test_user",
                "test_sub",
                1L,
                0L,
                1L,
                0L,
                "up",
                Instant.now().toString(),
                Instant.now().toString(),
                false, "ACS", PostType.DISCUSSION, false, null, List.of(), ContentStatus.PUBLISHED
        );

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");
        when(postService.createPost("test post",
                "test content",
                "test_user",
                "test_sub",
                null,
                null,
                PostType.DISCUSSION,
                new MaterialDetails(null, null, null, null),
                null)).thenReturn(mockPost);
        when(postService.toPostResponses(List.of(mockPost), "test_user")).thenReturn(List.of(response));

        mockMvc.perform(multipart("/api/v1/posts")
                .param("title", "test post")
                .param("content", "test content")
                .param("community", "test_sub"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("test post"));
    }

    /**
     * Update an existing post.
     * Expected result: return the mocked postResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testUpdatePost() throws Exception {
        UUID postId = UUID.randomUUID();
        Post mockPost = new Post();
        mockPost.setId(postId);
        mockPost.setTitle("test post");
        mockPost.setContent("test content");

        UpdatePostRequest request = new UpdatePostRequest();
        request.setTitle("test post");
        request.setContent("test content");

        PostDto.PostResponse response = new PostDto.PostResponse(
                postId,
                "test post",
                "test content",
                null,
                null,
                "test_user",
                "test_sub",
                1L,
                0L,
                1L,
                0L,
                "up",
                Instant.now().toString(),
                Instant.now().toString(),
                false, "ACS", PostType.DISCUSSION, false, null, List.of(), ContentStatus.PUBLISHED
        );

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");
        when(postService.updatePost(postId, request, "test_user")).thenReturn(mockPost);
        when(postService.toPostResponses(List.of(mockPost), "test_user")).thenReturn(List.of(response));

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/posts/{id}", postId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("test post"));
    }

    /**
     * Delete an existing post.
     * Expected result: postService.deletePost() invoked once.
     * @throws Exception
     */
    @Test
    public void testDeletePost() throws Exception {
        UUID postId = UUID.randomUUID();

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");

        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/posts/{id}", postId))
                .andExpect(status().isNoContent());

        verify(postService, times(1)).deletePost(postId, "test_user");
    }

    /**
     * Leave a valid vote on a post.
     * Expected result: returns the mocked VoteResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testVoteOnPost() throws Exception {
        UUID postId = UUID.randomUUID();
        VoteRequest request = new VoteRequest("up");
        VoteResponse response = new VoteResponse(
                1,
                0,
                1,
                "up"
        );

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");
        when(postVoteService.voteOnPost(postId, "test_user", "up")).thenReturn(response);

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/posts/{id}/vote", postId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userVote").value("up"));
    }
}