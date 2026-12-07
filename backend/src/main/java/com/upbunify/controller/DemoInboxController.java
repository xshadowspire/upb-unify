package com.upbunify.controller;

import com.upbunify.dto.DemoInboxMessageDto;
import com.upbunify.service.DemoInboxMailSender;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Mod demo: emailurile nu pleacă, le arată pagina /verify de aici.
 * Fără login, dar requestId e verificationId-ul aleator, pe care îl primește doar cine a făcut contul sau îi știe parola.
 */
@RestController
@RequestMapping("/demo-inbox")
@RequiredArgsConstructor
public class DemoInboxController {

    private final DemoInboxMailSender demoInbox;

    @GetMapping
    public List<DemoInboxMessageDto> list(@RequestParam UUID requestId) {
        return demoInbox.inbox(requestId);
    }
}
