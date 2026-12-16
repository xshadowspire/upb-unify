package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.SQLDelete;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "accounts")
@Getter
@Setter
@NoArgsConstructor
// Ștergere logică: rândul rămâne (postările îl referă), dar numele și emailul se eliberează, ca
// studentul să-și poată face din nou cont. "deleted-<id>" nu trece de validarea de la înregistrare,
// deci nu se poate ciocni cu un cont real.
@SQLDelete(sql = "UPDATE accounts SET deleted = true, username = 'deleted-' || id, email = 'deleted-' || id WHERE id = ?")
// UPDATE scrie doar coloanele schimbate: o salvare de profil simultană cu o suspendare n-o mai poate anula.
@DynamicUpdate
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @Column(unique = true, nullable = false, length = 100)
    private String email;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(length = 20)
    private String role = "USER";

    @Column(name = "display_name", length = 50)
    private String displayName;

    @Column(name = "avatar_url")
    private String avatarUrl;

    // Dedusă din domeniul emailului la înregistrare; null doar la conturile șterse.
    @ManyToOne
    @JoinColumn(name = "faculty_id")
    private Faculty faculty;

    // null până la codul din email: un astfel de cont nu primește token la login.
    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "deleted", nullable = false, columnDefinition = "boolean default false")
    private boolean deleted;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** Până când e suspendat (V16): citește, dar nu postează, comentează, votează, raportează sau moderează. */
    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    /** Data unei suspendări permanente. */
    public static final Instant PERMANENT = Instant.parse("9999-12-31T00:00:00Z");

    public boolean isSuspended() {
        return suspendedUntil != null && suspendedUntil.isAfter(Instant.now());
    }

    public Account(String username, String email, String password) {
        this.username = username;
        this.email = email;
        this.password = password;
    }
}
