package com.upbunify.dto;

import java.util.UUID;

public class PostDto {

    public record PostResponse(
            UUID id,
            String title,
            String content,
            String imageUrl,
            Integer filter,
            String author,
            String subreddit,
            long upvotes,
            long downvotes,
            long score,
            long commentCount,
            String userVote,
            String createdAt,
            String updatedAt,
            boolean deleted,
            // Codul facultății comunității (ACS); null = deschisă tuturor. Frontend-ul arată după el butoanele.
            String faculty
    ) {}
}
