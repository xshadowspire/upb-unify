package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Un rând din jurnalul moderatorilor (doar adăugare). actor e null când ascunderea a venit automat, după rapoarte. */
@Entity
@Table(name = "moderation_actions")
@Getter
@NoArgsConstructor
public class ModerationAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Account actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModerationActionType action;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "faculty_id")
    private Faculty faculty;

    /** Ținta unei acțiuni a adminului pe un cont (V16); atunci post și comment sunt null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    /** Doar la SUSPEND: până când ține suspendarea (Account.PERMANENT = permanent). */
    private Instant until;

    @Column(length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public ModerationAction(Account actor, ModerationActionType action, Moderatable target, String reason) {
        this.actor = actor;
        this.action = action;
        this.post = target instanceof Post p ? p : null;
        this.comment = target instanceof Comment c ? c : null;
        this.faculty = target.community().getFaculty();
        this.reason = reason;
    }

    /** O acțiune a adminului pe un cont; faculty e cea a numirii sau a contului, pentru filtrul din Audit. */
    public ModerationAction(Account actor, ModerationActionType action, Account account, Faculty faculty, String reason,
                            Instant until) {
        this.actor = actor;
        this.action = action;
        this.account = account;
        this.faculty = faculty;
        this.reason = reason;
        this.until = until;
    }
}
