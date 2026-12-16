package com.upbunify.dto;

import com.upbunify.model.Account;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/** /admin → Utilizatori (userflow §9). */
public class AdminDto {

    /** Un cont din căutare. suspendedUntil e null dacă nu e suspendat acum; 9999-12-31 = permanent. */
    public record User(String username, String email, String displayName, String faculty, String role,
                       Instant createdAt, Instant suspendedUntil, List<String> moderatorOf) {

        public static User of(Account account, List<String> moderatorOf) {
            return new User(account.getUsername(), account.getEmail(), account.getDisplayName(),
                    account.getFaculty() == null ? null : account.getFaculty().getCode(), account.getRole(),
                    // created_at e fără fus orar, în ora serverului (UTC pe VM); fără zonă, browserul l-ar citi ca oră locală.
                    account.getCreatedAt() == null ? null : account.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant(),
                    account.isSuspended() ? account.getSuspendedUntil() : null, moderatorOf);
        }
    }

    /** days: 1, 7 sau 30; lipsă = permanent. Studentul vede motivul în notificare. */
    public record SuspendRequest(Integer days, @NotBlank @Size(max = 500) String reason) {
    }
}
