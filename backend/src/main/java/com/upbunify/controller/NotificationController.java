package com.upbunify.controller;

import com.upbunify.dto.NotificationDto;
import com.upbunify.dto.PageResponse;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Notificările contului logat; vizitatorii primesc 401 din SecurityConfig. */
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthenticationService authenticationService;

    @GetMapping
    public ResponseEntity<PageResponse<NotificationDto>> list(@RequestParam(required = false) Long cursor) {
        return ResponseEntity.ok(notificationService.page(authenticationService.requireAuthenticatedUsername(), cursor));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> unreadCount() {
        return ResponseEntity.ok(Map.of("count",
                notificationService.unreadCount(authenticationService.requireAuthenticatedUsername())));
    }

    /** { "ids": [1, 2] } marchează doar acelea, { "all": true } pe toate. */
    @PostMapping("/read")
    public ResponseEntity<Void> read(@RequestBody ReadRequest request) {
        notificationService.markRead(authenticationService.requireAuthenticatedUsername(), request.ids(), Boolean.TRUE.equals(request.all()));
        return ResponseEntity.noContent().build();
    }

    // Boolean, nu boolean: Jackson 3 refuză un primitiv care lipsește din JSON.
    public record ReadRequest(List<Long> ids, Boolean all) {
    }
}
