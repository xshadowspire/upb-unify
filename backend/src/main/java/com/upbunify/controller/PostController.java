package com.upbunify.controller;

import com.upbunify.dto.PageResponse;
import com.upbunify.annotation.RateLimit;
import com.upbunify.dto.PostDto;
import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.dto.VoteResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.MaterialKind;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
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

    /** Feed-ul principal; FACULTY și FOLLOWING cer login. */
    @GetMapping("/posts")
    public ResponseEntity<PageResponse<PostDto.PostResponse>> getPosts(
            @RequestParam(defaultValue = "ALL") PostService.FeedScope scope,
            @RequestParam(defaultValue = "NEW") PostService.FeedSort sort,
            @RequestParam(required = false) PostType type,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(postService.getHomeFeed(
                scope, sort, type, cursor, limit, authenticationService.currentUsernameOrNull()));
    }

    @GetMapping("/communities/{name}/posts")
    public ResponseEntity<PageResponse<PostDto.PostResponse>> getSubredditPosts(
            @PathVariable String name,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        LOGGER.info("GET /communities/{}/posts request received.", name);
        return ResponseEntity.ok(postService.getCommunityFeed(
                name, cursor, limit, authenticationService.currentUsernameOrNull()));
    }

    @GetMapping("/faculties/{slug}/materials")
    public ResponseEntity<List<PostDto.PostResponse>> getFacultyMaterials(@PathVariable String slug) {
        return ResponseEntity.ok(postService.getFacultyMaterials(slug, authenticationService.currentUsernameOrNull()));
    }

    @GetMapping("/posts/{id}")
    public ResponseEntity<PostDto.PostResponse> getPostById(@PathVariable UUID id) {
        LOGGER.info("GET /posts/{} request received", id);

        Post post = postService.getPostById(id);
        PostDto.PostResponse postResponse = postService.toPostResponses(
                List.of(post), authenticationService.currentUsernameOrNull()).getFirst();

        LOGGER.info("GET /posts/{} request successful", id);
        return ResponseEntity.ok(postResponse);
    }

    @RateLimit(requests = 15)
    @PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostDto.PostResponse> createPost(
            @RequestParam String title,
            // Swagger UI omite câmpurile goale; fără valoare implicită, posts.content (NOT NULL) primea null.
            @RequestParam(defaultValue = "") String content,
            @RequestParam String community,
            @RequestParam(required = false) MultipartFile image,
            @RequestParam(required = false) Integer filter,
            @RequestParam(defaultValue = "DISCUSSION") PostType type,
            // Doar pentru type=MATERIAL; serviciul le verifică.
            @RequestParam(required = false) String courseName,
            @RequestParam(required = false) Short studyYear,
            @RequestParam(required = false) Short semester,
            @RequestParam(required = false) MaterialKind materialKind,
            // Id-urile de la POST /uploads, doar la un material.
            @RequestParam(required = false) List<UUID> attachmentIds) throws IOException {
        String authorUsername = authenticationService.requireAuthenticatedUsername();

        LOGGER.info(
                "POST /posts request received - title: {}, author: {}, community: {}",
                title, authorUsername, community);

        Post post = postService.createPost(title, content, authorUsername, community, image, filter,
                type, new MaterialDetails(courseName, studyYear, semester, materialKind), attachmentIds);
        PostDto.PostResponse postResponse = postService.toPostResponses(List.of(post), authorUsername).getFirst();

        LOGGER.info("POST /posts request successful - created post ID: {}", post.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(postResponse);
    }

    // Ca la creare: fiecare editare trece titlul și textul prin AI (din Faza 6).
    @RateLimit(requests = 15)
    @PutMapping(value = "/posts/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PostDto.PostResponse> updatePost(
            @PathVariable UUID id,
            @Valid @RequestBody UpdatePostRequest request) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /posts/{} request received from user: {}", id, currentUsername);

        Post post = postService.updatePost(id, request, currentUsername);
        PostDto.PostResponse postResponse = postService.toPostResponses(List.of(post), currentUsername).getFirst();

        LOGGER.info("PUT /posts/{} request successful", id);
        return ResponseEntity.ok(postResponse);
    }

    @DeleteMapping("/posts/{id}")
    public ResponseEntity<Void> deletePost(@PathVariable UUID id) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("DELETE /posts/{} request received from user: {}", id, currentUsername);

        postService.deletePost(id, currentUsername);

        LOGGER.info("DELETE /posts/{} request successful", id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/posts/{id}/pin")
    public ResponseEntity<PostDto.PostResponse> pinPost(@PathVariable UUID id) {
        return setPinned(id, true);
    }

    @DeleteMapping("/posts/{id}/pin")
    public ResponseEntity<PostDto.PostResponse> unpinPost(@PathVariable UUID id) {
        return setPinned(id, false);
    }

    private ResponseEntity<PostDto.PostResponse> setPinned(UUID id, boolean pinned) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        Post post = postService.setPinned(id, pinned, currentUsername);
        return ResponseEntity.ok(postService.toPostResponses(List.of(post), currentUsername).getFirst());
    }

    @PutMapping("/posts/{id}/vote")
    public ResponseEntity<VoteResponse> voteOnPost(
            @PathVariable UUID id,
            @Valid @RequestBody VoteRequest request) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        LOGGER.info(
                "PUT /posts/{}/vote request received from user: {} with voteType: {}",
                id, currentUsername, request.voteType());

        VoteResponse voteResponse = postVoteService.voteOnPost(id, currentUsername, request.voteType());

        LOGGER.info("PUT /posts/{}/vote request successful", id);
        return ResponseEntity.ok(voteResponse);
    }
}
