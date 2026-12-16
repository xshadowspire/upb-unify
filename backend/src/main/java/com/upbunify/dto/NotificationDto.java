package com.upbunify.dto;

import com.upbunify.model.Account;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import com.upbunify.model.Notification;
import com.upbunify.model.NotificationType;
import com.upbunify.model.Post;

import java.time.Instant;
import java.util.UUID;

/**
 * O notificare pentru pagină: textul și linkul le face frontend-ul din tip și câmpuri. actor e null când contul
 * lui s-a șters; post, community, comment și faculty sunt null la tipurile care nu le au. action și reason vin
 * doar la CONTENT_MODERATED și ACCOUNT_SUSPENDED; until doar la ACCOUNT_SUSPENDED (9999-12-31 = permanent).
 */
public record NotificationDto(Long id, NotificationType type, boolean read, Instant createdAt, String actor,
                              UUID postId, String postTitle, String community, UUID commentId, FacultyDto faculty,
                              ModerationActionType action, String reason, Instant until) {

    public static NotificationDto of(Notification notification) {
        Account actor = notification.getActor();
        Post post = notification.getPost();
        ModerationAction moderation = notification.getModerationAction();
        return new NotificationDto(
                notification.getId(),
                notification.getType(),
                notification.getReadAt() != null,
                notification.getCreatedAt(),
                actor == null || actor.isDeleted() ? null : actor.getUsername(),
                post == null ? null : post.getId(),
                post == null ? null : post.getTitle(),
                post == null ? null : post.getSubreddit().getName(),
                notification.getComment() == null ? null : notification.getComment().getId(),
                FacultyDto.of(notification.getFaculty()),
                moderation == null ? null : moderation.getAction(),
                moderation == null ? null : moderation.getReason(),
                moderation == null ? null : moderation.getUntil());
    }
}
