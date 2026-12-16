package com.upbunify.controller;

import com.upbunify.dto.AdminDto;
import com.upbunify.dto.ModerationDto.LogEntry;
import com.upbunify.dto.ModeratorDto;
import com.upbunify.dto.PageResponse;
import com.upbunify.model.ModerationActionType;
import com.upbunify.service.AdminService;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.ModerationService;
import com.upbunify.service.ModeratorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Doar pentru admin; verificarea e în servicii (PermissionService.requireAdmin), nu aici. */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ModeratorService moderatorService;
    private final AdminService adminService;
    private final ModerationService moderationService;
    private final AuthenticationService authenticationService;

    /** Cel mult 20 de conturi după nume sau email; fără q, cele mai noi. */
    @GetMapping("/users")
    public List<AdminDto.User> users(@RequestParam(required = false) String q) {
        return adminService.users(q);
    }

    /** { "days": 1 | 7 | 30 (lipsă = permanent), "reason": ... }; întoarce contul cu noua stare. */
    @PostMapping("/users/{username}/suspend")
    public AdminDto.User suspend(@PathVariable String username, @Valid @RequestBody AdminDto.SuspendRequest request) {
        return adminService.suspend(username, request);
    }

    @PostMapping("/users/{username}/unsuspend")
    public AdminDto.User unsuspend(@PathVariable String username) {
        return adminService.unsuspend(username);
    }

    /** Tot jurnalul, cele mai noi primele; un filtru lipsă nu filtrează. from și to sunt zile (2026-12-16), inclusiv. */
    @GetMapping("/audit")
    public PageResponse<LogEntry> audit(@RequestParam(required = false) String actor,
                                        @RequestParam(required = false) ModerationActionType action,
                                        @RequestParam(required = false) String faculty,
                                        @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
                                        @RequestParam(required = false) Long cursor) {
        return moderationService.audit(actor, action, faculty, from, to, cursor,
                authenticationService.requireAuthenticatedUsername());
    }

    @GetMapping("/moderators")
    public ResponseEntity<List<ModeratorDto>> getModerators() {
        return ResponseEntity.ok(moderatorService.list());
    }

    @PutMapping("/faculties/{code}/moderators/{username}")
    public ResponseEntity<Void> appointModerator(@PathVariable String code, @PathVariable String username) {
        moderatorService.appoint(code, username);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/faculties/{code}/moderators/{username}")
    public ResponseEntity<Void> removeModerator(@PathVariable String code, @PathVariable String username) {
        moderatorService.remove(code, username);
        return ResponseEntity.noContent().build();
    }
}
