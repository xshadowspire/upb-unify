package com.upbunify.mapper;

import com.upbunify.dto.SubredditDto;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.SubredditSummary;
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

    public SubredditDto.SubredditResponse mapSummaryToResponse(SubredditSummary summary) {
        return new SubredditDto.SubredditResponse(
                summary.getId(),
                summary.getName(),
                summary.getDisplayName(),
                summary.getDescription(),
                summary.getMemberCount(),
                summary.getPostCount(),
                summary.getIconURL(),
                summary.getCreatedAt()
        );
    }
}
