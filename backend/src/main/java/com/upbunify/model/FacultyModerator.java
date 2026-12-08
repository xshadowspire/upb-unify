package com.upbunify.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Un moderator al unei facultăți, numit de admin (V10). */
@Entity
@Table(name = "faculty_moderators")
@IdClass(FacultyModeratorId.class)
@Getter
@NoArgsConstructor
public class FacultyModerator {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "faculty_id", nullable = false)
    private Faculty faculty;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointed_by")
    private Account appointedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public FacultyModerator(Faculty faculty, Account account, Account appointedBy) {
        this.faculty = faculty;
        this.account = account;
        this.appointedBy = appointedBy;
        this.createdAt = Instant.now();
    }
}
