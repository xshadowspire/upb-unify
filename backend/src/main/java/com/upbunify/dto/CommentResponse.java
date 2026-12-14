package com.upbunify.dto;

import com.upbunify.model.ContentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CommentResponse(
        UUID id,
        UUID postId,
        UUID parentId,
        String content,
        String author,
        long upvotes,
        long downvotes,
        long score,
        String userVote,
        Instant createdAt,
        Instant updatedAt,
        boolean deleted,
        List<CommentResponse> replies,
        // Ca la postări: HIDDEN doar pentru autor și moderatori, ceilalți văd REMOVED și [removed].
        ContentStatus status
) {
    public CommentResponse {
        replies = replies == null ? List.of() : List.copyOf(replies);
    }
}
