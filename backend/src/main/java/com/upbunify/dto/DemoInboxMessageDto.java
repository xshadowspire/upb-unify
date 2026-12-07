package com.upbunify.dto;

import com.upbunify.model.DemoInboxMessage;

import java.time.Instant;

public record DemoInboxMessageDto(String to, String subject, String body, Instant createdAt) {

    public static DemoInboxMessageDto of(DemoInboxMessage message) {
        return new DemoInboxMessageDto(message.getToEmail(), message.getSubject(), message.getBody(), message.getCreatedAt());
    }
}
