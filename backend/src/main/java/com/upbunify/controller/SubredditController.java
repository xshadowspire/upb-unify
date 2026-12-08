package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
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

// În API se cheamă „communities”; tabelul și clasele păstrează numele vechi (subreddits).
@RestController
@RequestMapping(value = "/communities", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class SubredditController {

    private final SubredditService subredditService;
    private final SubredditMapper subredditMapper;
    private static final Logger LOGGER = LoggerFactory.getLogger(SubredditController.class);

    @RateLimit(requests = 15)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SubredditDto.SubredditResponse> createNewSubreddit(
            @Valid @RequestBody SubredditDto.CreateSubredditRequest request) {
        LOGGER.info("Create community request received for name: {}", request.name());
        Subreddit savedSub = subredditService.createSubreddit(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(withFollows(savedSub));
    }

    @GetMapping
    public ResponseEntity<List<SubredditDto.SubredditResponse>> getAllSubreddits() {
        List<SubredditDto.SubredditResponse> subreddits = subredditService.getAllSubreddits()
                .stream()
                .map(subredditMapper::mapToResponse)
                .sorted(Comparator.comparing(SubredditDto.SubredditResponse::getPostCount, Comparator.reverseOrder()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(subredditService.addFollows(subreddits));
    }

    @GetMapping("/by-creator/{username}")
    public ResponseEntity<List<SubredditDto.SubredditResponse>> getByCreator(
            @PathVariable String username) {
        List<SubredditDto.SubredditResponse> subreddits = subredditService.getSubredditsByCreatorUsername(username)
                .stream()
                .map(subredditMapper::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(subredditService.addFollows(subreddits));
    }

    @GetMapping("/{name}")
    public ResponseEntity<SubredditDto.SubredditResponse> getSubredditByName(
            @PathVariable String name) {
        LOGGER.info("Get community request received for name: {}", name);
        return ResponseEntity.ok(withFollows(subredditService.getSubredditByName(name)));
    }

    @RateLimit(requests = 15)
    @PutMapping(value = "/{name}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SubredditDto.SubredditResponse> editSubreddit(
            @PathVariable String name,
            @Valid @RequestBody SubredditDto.EditSubredditRequest request) {
        LOGGER.info("Edit community request received for name: {}", name);
        return ResponseEntity.ok(withFollows(subredditService.editSubreddit(name, request)));
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<Void> deleteSubreddit(@PathVariable String name) {
        LOGGER.info("Delete community request received for name: {}", name);
        subredditService.deleteSubreddit(name);
        return ResponseEntity.noContent().build();
    }

    // PUT și DELETE pe aceeași resursă: al doilea click la rând nu schimbă nimic și nu dă eroare.
    @RateLimit(requests = 30)
    @PutMapping("/{name}/follow")
    public ResponseEntity<SubredditDto.SubredditResponse> follow(@PathVariable String name) {
        return ResponseEntity.ok(withFollows(subredditService.setFollowing(name, true)));
    }

    @RateLimit(requests = 30)
    @DeleteMapping("/{name}/follow")
    public ResponseEntity<SubredditDto.SubredditResponse> unfollow(@PathVariable String name) {
        return ResponseEntity.ok(withFollows(subredditService.setFollowing(name, false)));
    }

    private SubredditDto.SubredditResponse withFollows(Subreddit subreddit) {
        return subredditService.addFollows(List.of(subredditMapper.mapToResponse(subreddit))).getFirst();
    }
}
