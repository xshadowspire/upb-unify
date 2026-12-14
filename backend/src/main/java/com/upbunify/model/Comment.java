package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "comments", indexes = {
        @Index(name = "idx_comments_post_parent", columnList = "post_id,parent_comment_id"),
        @Index(name = "idx_comments_parent", columnList = "parent_comment_id")
})
@Getter
@Setter
@NoArgsConstructor
public class Comment implements Moderatable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "content", nullable = false, length = 1000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Account author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_comment_id")
    private Comment parentComment;

    @OneToMany(mappedBy = "parentComment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC, id ASC")
    @BatchSize(size = 25)
    private List<Comment> replies = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContentStatus status = ContentStatus.PUBLISHED;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Comment(String content, Account author, Post post) {
        this.content = Objects.requireNonNull(content, "content must not be null");
        this.author = Objects.requireNonNull(author, "author must not be null");
        this.post = Objects.requireNonNull(post, "post must not be null");
    }

    public void editContent(String newContent) {
        if (isDeleted()) {
            throw new IllegalStateException("Deleted comments cannot be edited");
        }
        this.content = Objects.requireNonNull(newContent, "content must not be null");
    }

    public void softDelete() {
        this.deletedAt = Instant.now();
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    @Override
    public Subreddit community() {
        return post.getSubreddit();
    }

    public void addReply(Comment reply) {
        Objects.requireNonNull(reply, "reply must not be null");
        if (!Objects.equals(this.post.getId(), reply.getPost().getId())) {
            throw new IllegalArgumentException("Reply must belong to the same post as its parent");
        }
        this.replies.add(reply);
        reply.setParentComment(this);
    }

    public List<Comment> getReplies() {
        return Collections.unmodifiableList(replies);
    }
}
