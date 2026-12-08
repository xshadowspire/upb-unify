package com.upbunify.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

public class SubredditDto {
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SubredditResponse {
        private UUID id;
        private String name;
        private String displayName;
        private String description;
        private long postCount;
        private String iconUrl;
        private Instant createdAt;
        /** Cine a făcut-o (frontend-ul arată după el Edit și Delete); null la cea principală și după ștergerea contului. */
        private String creator;
        /** Codul facultății (ACS); null = deschisă tuturor studenților. */
        private String faculty;
        /** FACULTY (principala facultății), YEAR, COURSE, CLUB sau GENERAL (deschisă tuturor). */
        private String kind;
        /** Numele comunității principale de deasupra; null la cea principală și la cele deschise. */
        private String parent;
        /** Le completează SubredditService.addFollows, după maparea de bază. */
        private long followerCount;
        private boolean following;
    }

    public record CreateSubredditRequest(
        @NotBlank(message = "Community name cannot be blank")
        @Size(min = 3, max = 50, message = "Community name must be between 3-50 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Community name must be alphanumeric with underscore only")
        String name,

        // Limitele urmează coloanele din V1__baseline_schema.sql (display_name 50, icon_url 255).
        @NotBlank(message = "Community display name cannot be blank")
        @Size(min = 3, max = 50, message = "Community display name must be between 3-50 characters")
        String displayName,

        @NotBlank(message = "Community description cannot be blank")
        @Size(max = 500, message = "Community description must not exceed 500 characters")
        String description,

        @Size(max = 255, message = "Icon URL must not exceed 255 characters")
        String iconUrl,

        // Ce fel de sub-comunitate face studentul sub facultatea lui; lipsă = CLUB. La admin se ignoră (GENERAL).
        @Pattern(regexp = "YEAR|COURSE|CLUB", message = "Kind must be YEAR, COURSE or CLUB")
        String kind
    ) {}

    public record EditSubredditRequest(
        @Size(min = 3, max = 50, message = "Display name must be between 3-50 characters")
        String displayName,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Size(max = 255, message = "Icon URL must not exceed 255 characters")
        String iconUrl
    ) {}
}
