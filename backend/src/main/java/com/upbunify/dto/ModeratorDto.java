package com.upbunify.dto;

import com.upbunify.model.FacultyModerator;

import java.time.Instant;

/** Un rând din lista de moderatori de pe pagina /admin. */
public record ModeratorDto(String faculty, String facultyName, String username, String displayName, Instant appointedAt) {
    public static ModeratorDto of(FacultyModerator moderator) {
        return new ModeratorDto(moderator.getFaculty().getCode(), moderator.getFaculty().getName(),
                moderator.getAccount().getUsername(), moderator.getAccount().getDisplayName(), moderator.getCreatedAt());
    }
}
