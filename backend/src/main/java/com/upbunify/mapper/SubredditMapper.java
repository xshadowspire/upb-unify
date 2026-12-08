package com.upbunify.mapper;

import com.upbunify.dto.SubredditDto;
import com.upbunify.model.Subreddit;
import org.springframework.stereotype.Component;

@Component
public class SubredditMapper {

    public SubredditDto.SubredditResponse mapToResponse(Subreddit subreddit) {
        return new SubredditDto.SubredditResponse(
                subreddit.getId(),
                subreddit.getName(),
                subreddit.getDisplayName(),
                subreddit.getDescription(),
                subreddit.getPostCount(),
                subreddit.getIconURL(),
                subreddit.getCreatedAt(),
                subreddit.getCreator() == null || subreddit.getCreator().isDeleted() ? null : subreddit.getCreator().getUsername(),
                subreddit.getFaculty() == null ? null : subreddit.getFaculty().getCode(),
                subreddit.getKind().name(),
                subreddit.getParent() == null ? null : subreddit.getParent().getName(),
                0,
                false
        );
    }
}
