package com.upbunify.service;

import com.upbunify.dto.DemoInboxMessageDto;
import com.upbunify.model.DemoInboxMessage;
import com.upbunify.repository.DemoInboxMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Modul demo: nu trimitem emailuri reale, le păstrăm în baza de date și le arată GET /demo-inbox.
 * shortcut: mesajele rămân în tabel pentru totdeauna; dacă tabelul crește, șterge-le pe cele mai vechi de o zi.
 */
@Service
@RequiredArgsConstructor
public class DemoInboxMailSender implements MailSender {

    private final DemoInboxMessageRepository messageRepository;

    @Override
    public void send(UUID requestId, String to, String subject, String body) {
        messageRepository.save(new DemoInboxMessage(requestId, to, subject, body));
    }

    /** Emailurile unei cereri, cel mai nou primul. */
    public List<DemoInboxMessageDto> inbox(UUID requestId) {
        return messageRepository.findByRequestIdOrderByIdDesc(requestId).stream().map(DemoInboxMessageDto::of).toList();
    }
}
