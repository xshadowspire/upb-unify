package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.dto.AttachmentDto;
import com.upbunify.service.AttachmentService;
import com.upbunify.service.AuthenticationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final AuthenticationService authenticationService;

    /** Un fișier pentru un material, înainte de publicare; POST /posts primește apoi id-ul în attachmentIds. */
    @RateLimit(requests = 10)
    @PostMapping(value = "/uploads", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentDto> upload(@RequestParam MultipartFile file) {
        String username = authenticationService.requireAuthenticatedUsername();
        return ResponseEntity.status(HttpStatus.CREATED).body(AttachmentDto.of(attachmentService.upload(file, username)));
    }

    /** 302 către un link semnat de 5 minute. Și pentru vizitatori: până în Faza 5 oricine vede tot (decis pe 7 dec). */
    @RateLimit(requests = 30)
    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<Void> download(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(
                attachmentService.downloadUrl(id, authenticationService.currentUsernameOrNull()))).build();
    }
}
