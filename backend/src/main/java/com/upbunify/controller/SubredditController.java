package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.dto.ApiResponse;
import com.upbunify.dto.SubredditDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.mapper.SubredditMapper;
import com.upbunify.model.Subreddit;
import com.upbunify.service.SubredditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/subreddits", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class SubredditController {

    private final SubredditService subredditService;
    private final SubredditMapper subredditMapper;
    private static final Logger LOGGER = LoggerFactory.getLogger(SubredditController.class);

    @RateLimit(requests = 15)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SubredditDto.SubredditResponse>> createNewSubreddit(
            @Valid @RequestBody SubredditDto.CreateSubredditRequest request) {
        LOGGER.info("Create subreddit request received for subreddit name: {}", request.name());
        Subreddit savedSub = subredditService.createSubreddit(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(subredditMapper.mapToResponse(savedSub)));
    }

    @GetMapping
    public ResponseEntity<SubredditDto.SubredditListResponse> getAllSubreddits() {
        List<SubredditDto.SubredditResponse> subreddits = subredditService.getAllSubredditSummaries()
                .stream()
                .map(subredditMapper::mapSummaryToResponse)
                .sorted(Comparator.comparing(SubredditDto.SubredditResponse::getPostCount, Comparator.reverseOrder()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(new SubredditDto.SubredditListResponse(true, subreddits, subreddits.size()));
    }

    @GetMapping("/by-creator/{username}")
    public ResponseEntity<ApiResponse<List<SubredditDto.SubredditResponse>>> getByCreator(
            @PathVariable String username) {
        List<SubredditDto.SubredditResponse> subreddits = subredditService.getSubredditsByCreatorUsername(username)
                .stream()
                .map(subredditMapper::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(subreddits));
    }

    @GetMapping("/{name}")
    public ResponseEntity<ApiResponse<SubredditDto.SubredditResponse>> getSubredditByName(
            @PathVariable String name) {
        LOGGER.info("Get subreddit request received for subreddit name: {}", name);
        Subreddit subreddit = subredditService.getSubredditByName(name);
        return ResponseEntity.ok(ApiResponse.success(subredditMapper.mapToResponse(subreddit)));
    }

    @RateLimit(requests = 15)
    @PutMapping(value = "/{name}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SubredditDto.SubredditResponse>> editSubreddit(
            @PathVariable String name,
            @Valid @RequestBody SubredditDto.EditSubredditRequest request) {
        LOGGER.info("Edit subreddit request received for subreddit name: {}", name);
        Subreddit editedSubreddit = subredditService.editSubreddit(name, request);
        return ResponseEntity.ok(ApiResponse.success(subredditMapper.mapToResponse(editedSubreddit)));
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<ApiResponse<String>> deleteSubreddit(@PathVariable String name) {
        LOGGER.info("Delete subreddit request received for subreddit name: {}", name);
        subredditService.deleteSubreddit(name);
        return ResponseEntity.ok(ApiResponse.success("Subreddit deleted successfully"));
    }
}
