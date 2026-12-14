package com.upbunify.service;

import com.upbunify.dto.VoteResponse;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.Post;
import com.upbunify.model.PostVote;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.PostVoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class PostVoteService {

    private final PostVoteRepository postVoteRepository;
    private final PostRepository postRepository;
    private final AccountRepository accountRepository;
    private final PermissionService permissionService;
    private static final Logger LOGGER = LoggerFactory.getLogger(PostVoteService.class);

    public PostVoteService(PostVoteRepository postVoteRepository,
                           PostRepository postRepository,
                           AccountRepository accountRepository,
                           PermissionService permissionService) {
        this.postVoteRepository = postVoteRepository;
        this.postRepository = postRepository;
        this.accountRepository = accountRepository;
        this.permissionService = permissionService;
    }

    @Transactional
    public VoteResponse voteOnPost(UUID postId, String currentUsername, String voteType) {
        // postId, utilizatorul și voteType (up|down|none) vin deja validate din controller.
        Account account = accountRepository.findByUsername(currentUsername)
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "Vote failed: account not found with username: {}", currentUsername);
                    return new UnauthorizedException("User not found");
                });
        Long accountId = account.getId();

        Optional<Short> existingVoteType =
                postVoteRepository.findVoteTypeByPostIdAndAccountId(postId, accountId);

        switch (voteType) {
            case "none" -> {
                if (existingVoteType.isEmpty() && !postRepository.existsById(postId)) {
                    LOGGER.warn("Vote failed: post not found with ID: {}", postId);
                    throw new ResourceNotFoundException("Post not found: " + postId);
                }
                if (existingVoteType.isPresent()) {
                    postVoteRepository.deleteByPostIdAndAccountId(postId, accountId);
                    LOGGER.info("Vote removed for post ID: {} by user: {}", postId, currentUsername);
                }
                return buildVoteResponse(postId, "none");
            }
            case "up", "down" -> {
                short newVoteType = "up".equals(voteType) ? PostVote.UPVOTE : PostVote.DOWNVOTE;
                // O postare ștearsă, ascunsă sau scoasă nu mai primește voturi.
                Post post = postRepository.findById(postId).filter(found -> !found.isDeleted() && found.isPublished())
                        .orElseThrow(() -> {
                            LOGGER.warn("Vote failed: post not found with ID: {}", postId);
                            return new ResourceNotFoundException("Post not found: " + postId);
                        });
                // Doar votul nou se verifică: un vot vechi se poate retrage oricând ("none" de mai sus).
                permissionService.requireParticipation(account, post.getSubreddit());
                if (existingVoteType.isEmpty() || existingVoteType.get() != newVoteType) {
                    postVoteRepository.upsertVote(accountId, postId, newVoteType);
                    LOGGER.info(
                            "Vote {} for post ID: {} by user: {}",
                            voteType.equals("up") ? "upvoted" : "downvoted",
                            postId,
                            currentUsername);
                }
                return buildVoteResponse(postId, voteType);
            }
            default -> throw new IllegalArgumentException("Invalid vote type: " + voteType);
        }
    }

    private VoteResponse buildVoteResponse(UUID postId, String userVote) {
        long upvotes = 0L;
        long downvotes = 0L;
        for (Object[] row : postVoteRepository.countGroupedByPostId(postId)) {
            short type = ((Number) row[0]).shortValue();
            long count = ((Number) row[1]).longValue();
            if (type == PostVote.UPVOTE) {
                upvotes = count;
            } else if (type == PostVote.DOWNVOTE) {
                downvotes = count;
            }
        }
        return new VoteResponse(upvotes, downvotes, upvotes - downvotes, userVote);
    }
}
