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
                subreddit.getMemberCount(),
                subreddit.getPostCount(),
                subreddit.getIconURL(),
                subreddit.getCreatedAt()
        );
    }
}
