package com.upbunify.dto;

public record VoteResponse(
        long upvotes,
        long downvotes,
        long score,
        String userVote
) {
}
