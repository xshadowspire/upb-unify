package com.upbunify.service;

import java.util.UUID;

/**
 * Trimite emailurile aplicației. Azi e doar {@link DemoInboxMailSender}; emailul real înseamnă un SmtpMailSender
 * care implementează aceeași interfață (vezi architecture.md §8.1).
 */
public interface MailSender {

    /** @param requestId cererea care a produs emailul (verificationId); după el îl găsește Inbox-ul demo */
    void send(UUID requestId, String to, String subject, String body);
}
