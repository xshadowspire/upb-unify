package com.upbunify.dto;

import com.upbunify.model.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class ModerationDto {

    public enum TargetType { POST, COMMENT }

    /** POST /reports: ce se raportează și de ce; details e opțional. */
    public record ReportRequest(
            @NotNull TargetType targetType,
            @NotNull UUID targetId,
            @NotNull ReportReason reason,
            @Size(max = 500) String details) {
    }

    /** POST /mod/...: motivul, pe care îl vede autorul; obligatoriu doar la remove. */
    public record ModerationRequest(@Size(max = 500) String reason) {
    }
}
