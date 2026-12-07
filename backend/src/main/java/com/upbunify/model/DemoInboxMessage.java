package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Un email pe care aplicația l-ar fi trimis; în modul demo îl arată pagina /verify. */
@Entity
@Table(name = "demo_inbox_messages")
@Getter
@NoArgsConstructor
public class DemoInboxMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "to_email", nullable = false, length = 100)
    private String toEmail;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public DemoInboxMessage(UUID requestId, String toEmail, String subject, String body) {
        this.requestId = requestId;
        this.toEmail = toEmail;
        this.subject = subject;
        this.body = body;
    }
}
