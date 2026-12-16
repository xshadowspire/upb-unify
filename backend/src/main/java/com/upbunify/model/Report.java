package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Un raport pe o postare sau pe un comentariu (exact una dintre ele); faculty e cea a comunității, pentru coada din blocul 3. */
@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id", nullable = false)
    private Account reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "faculty_id")
    private Faculty faculty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportReason reason;

    @Column(length = 500)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReportStatus status = ReportStatus.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Report(Account reporter, Moderatable target, ReportReason reason, String details) {
        this.reporter = reporter;
        this.post = target instanceof Post p ? p : null;
        this.comment = target instanceof Comment c ? c : null;
        this.faculty = target.community().getFaculty();
        this.reason = reason;
        this.details = details;
    }

    /** Decizia moderatorului: RESOLVED la ascundere sau scoatere, DISMISSED la păstrare sau restaurare. */
    public void close(ReportStatus to) {
        this.status = to;
    }
}
