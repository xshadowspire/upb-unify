package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.dto.ModerationDto.ModerationRequest;
import com.upbunify.dto.ModerationDto.ReportRequest;
import com.upbunify.dto.ModerationDto.TargetType;
import com.upbunify.model.ModerationActionType;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.ModerationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequiredArgsConstructor
public class ModerationController {

    private final ModerationService moderationService;
    private final AuthenticationService authenticationService;

    /** Oricine e logat (architecture §6.1); 20 pe oră, ca raportarea să nu devină o unealtă de hărțuire. */
    @RateLimit(requests = 20, unit = TimeUnit.HOURS)
    @PostMapping(value = "/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> report(@Valid @RequestBody ReportRequest request) {
        moderationService.report(request, authenticationService.requireAuthenticatedUsername());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** Moderatorii facultății și adminul; corpul { "reason": ... } e opțional, în afară de remove. */
    @PostMapping("/mod/{target:posts|comments}/{id}/{action:hide|remove|restore}")
    public ResponseEntity<Void> moderate(@PathVariable String target, @PathVariable UUID id, @PathVariable String action,
                                         @Valid @RequestBody(required = false) ModerationRequest request) {
        moderationService.moderate(
                "posts".equals(target) ? TargetType.POST : TargetType.COMMENT,
                id,
                ModerationActionType.valueOf(action.toUpperCase(Locale.ROOT)),
                request == null ? null : request.reason(),
                authenticationService.requireAuthenticatedUsername());
        return ResponseEntity.noContent().build();
    }
}
