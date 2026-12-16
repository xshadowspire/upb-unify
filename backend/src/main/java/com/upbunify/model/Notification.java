package com.upbunify.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** O notificare pentru un cont (V14); post, comment și faculty sunt puse doar la tipurile care le au. */
@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Account recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Account actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "faculty_id")
    private Faculty faculty;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /** Doar la CONTENT_MODERATED: ce a făcut moderatorul și motivul. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderation_action_id")
    private ModerationAction moderationAction;

    public Notification(Account recipient, NotificationType type, Account actor, Post post, Comment comment, Faculty faculty) {
        this.recipient = recipient;
        this.type = type;
        this.actor = actor;
        this.post = post;
        this.comment = comment;
        this.faculty = faculty;
    }

    /** CONTENT_MODERATED pentru autor; moderatorul rămâne anonim, deci fără actor. post e și la un comentariu, pentru link. */
    public Notification(Account recipient, ModerationAction action) {
        this(recipient, NotificationType.CONTENT_MODERATED, null,
                action.getPost() != null ? action.getPost() : action.getComment().getPost(), action.getComment(), null);
        this.moderationAction = action;
    }

    /** ACCOUNT_SUSPENDED pentru contul suspendat: motivul și data vin din acțiune; adminul rămâne anonim. */
    public static Notification suspended(ModerationAction action) {
        Notification notification = new Notification(action.getAccount(), NotificationType.ACCOUNT_SUSPENDED,
                null, null, null, null);
        notification.moderationAction = action;
        return notification;
    }
}
