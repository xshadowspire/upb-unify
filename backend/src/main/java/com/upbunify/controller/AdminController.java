package com.upbunify.controller;

import com.upbunify.dto.ModeratorDto;
import com.upbunify.service.ModeratorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Doar pentru admin; verificarea e în ModeratorService (PermissionService), nu aici. */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ModeratorService moderatorService;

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
