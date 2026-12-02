package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.dto.ApiResponse;
import com.upbunify.dto.PostDto;
import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.dto.VoteResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Post;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.PostService;
import com.upbunify.service.PostVoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final PostVoteService postVoteService;
    private final AuthenticationService authenticationService;
    private static final Logger LOGGER = LoggerFactory.getLogger(PostController.class);

    @GetMapping("/posts")
    public ResponseEntity<ApiResponse<List<PostDto.PostResponse>>> getPosts(
            @RequestParam(required = false) String subreddit) {
        LOGGER.info("GET /posts request received with subreddit filter: {}", subreddit);

        List<Post> posts = postService.getAllPostsOrBySubreddit(subreddit);

        String currentUsername = authenticationService.currentUsernameOrNull();
        List<PostDto.PostResponse> postResponses = postService.toPostResponses(posts, currentUsername);

        LOGGER.info("GET /posts request successful, returned {} posts", postResponses.size());
        return ResponseEntity.ok(ApiResponse.success(postResponses));
    }

    @GetMapping("/subreddits/{name}/posts")
    public ResponseEntity<ApiResponse<List<PostDto.PostResponse>>> getSubredditPosts(
            @PathVariable String name) {
        LOGGER.info("GET /subreddits/{}/posts request received.", name);

        List<Post> posts = postService.getPostsBySubreddit(name);

        String currentUsername = authenticationService.currentUsernameOrNull();
        List<PostDto.PostResponse> postResponses = postService.toPostResponses(posts, currentUsername);

        LOGGER.info("GET /subreddits/{}/posts request successful, returned {} posts", name, postResponses.size());
        return ResponseEntity.ok(ApiResponse.success(postResponses));
    }

    @GetMapping("/posts/{id}")
    public ResponseEntity<ApiResponse<PostDto.PostResponse>> getPostById(@PathVariable UUID id) {
        LOGGER.info("GET /posts/{} request received", id);

        Post post = postService.getPostById(id);
        String currentUsername = authenticationService.currentUsernameOrNull();
        String userVote = postService.resolveUserVote(post, currentUsername);
        PostDto.PostResponse postResponse = postService.toPostResponse(post, userVote);

        LOGGER.info("GET /posts/{} request successful", id);
        return ResponseEntity.ok(ApiResponse.success(postResponse));
    }

    @RateLimit(requests = 15)
    @PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PostDto.PostResponse>> createPost(
            @RequestParam String title,
            // Swagger UI omite câmpurile goale; fără valoare implicită, posts.content (NOT NULL) primea null.
            @RequestParam(defaultValue = "") String content,
            @RequestParam String subreddit,
            @RequestParam(required = false) MultipartFile image,
            @RequestParam(required = false) Integer filter) throws IOException {
        String authorUsername = authenticationService.requireAuthenticatedUsername();

        LOGGER.info(
                "POST /posts request received - title: {}, author: {}, subreddit: {}",
                title, authorUsername, subreddit);

        Post post = postService.createPost(title, content, authorUsername, subreddit, image, filter);
        PostDto.PostResponse postResponse = postService.toPostResponse(post, "up");

        LOGGER.info("POST /posts request successful - created post ID: {}", post.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(postResponse));
    }

    @PutMapping(value = "/posts/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<PostDto.PostResponse>> updatePost(
            @PathVariable UUID id,
            @Valid @RequestBody UpdatePostRequest request) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /posts/{} request received from user: {}", id, currentUsername);

        Post post = postService.updatePost(id, request, currentUsername);
        String userVote = postService.resolveUserVote(post, currentUsername);
        PostDto.PostResponse postResponse = postService.toPostResponse(post, userVote);

        LOGGER.info("PUT /posts/{} request successful", id);
        return ResponseEntity.ok(ApiResponse.success(postResponse));
    }

    @DeleteMapping("/posts/{id}")
    public ResponseEntity<ApiResponse<String>> deletePost(@PathVariable UUID id) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("DELETE /posts/{} request received from user: {}", id, currentUsername);

        postService.deletePost(id, currentUsername);

        LOGGER.info("DELETE /posts/{} request successful", id);
        return ResponseEntity.ok(ApiResponse.success("Postarea a fost stearsa cu succes"));
    }

    @PutMapping("/posts/{id}/vote")
    public ResponseEntity<ApiResponse<VoteResponse>> voteOnPost(
            @PathVariable UUID id,
            @Valid @RequestBody VoteRequest request) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info(
                "PUT /posts/{}/vote request received from user: {} with voteType: {}",
                id, currentUsername, request.voteType());

        VoteResponse voteResponse = postVoteService.voteOnPost(id, currentUsername, request.voteType());

        LOGGER.info("PUT /posts/{}/vote request successful", id);
        return ResponseEntity.ok(ApiResponse.success(voteResponse));
    }
}
