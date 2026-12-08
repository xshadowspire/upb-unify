package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subreddits")
@Getter
@Setter
@NoArgsConstructor
public class Subreddit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 50)
    private String displayName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private long postCount = 0;

    // Nume explicit: strategia implicită ar genera "iconurl", iar schema are "icon_url".
    @Column(name = "icon_url")
    private String iconURL;

    // Null doar la comunitatea principală a unei facultăți, pe care n-o creează nimeni (V11).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id")
    @OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private Account creator;

    // Sub-comunitățile (an, materie, club) stau sub comunitatea principală a facultății; maximum 2 niveluri.
    // Eager, ca facultatea: lista de comunități se mapează după ce tranzacția s-a închis.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "parent_id")
    private Subreddit parent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CommunityKind kind = CommunityKind.GENERAL;

    // Postează, comentează și votează doar studenții ei (PermissionService). Null: deschisă tuturor, moderată de admin.
    // Eager: sunt doar 15 facultăți, iar lista de comunități se mapează după ce tranzacția s-a închis.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "faculty_id")
    private Faculty faculty;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public Subreddit(String name, String description, Account creator) {
        setName(name);
        this.description = description;
        this.creator = creator;
        this.faculty = creator.getFaculty();
    }

}
