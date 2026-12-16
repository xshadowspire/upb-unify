package com.upbunify.dto;

import com.upbunify.validator.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class AccountDto {

    @Data
    public static class RegistrationRequest {
        @NotBlank(message = "Username cannot be blank")
        @Size(min = 3, max = 20, message = "Username must be between 3 and 20 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Only alphanumeric characters and underscores allowed")
        private String username;

        @NotBlank(message = "Email cannot be blank")
        @Email(message = "Invalid email format")
        private String email;

        @NotBlank(message = "Password cannot be blank")
        @ValidPassword
        private String password;
    }

    @Data
    public static class LoginRequest {
        // Username sau email: un username nu poate conține „@”, deci se deosebesc sigur.
        @NotBlank(message = "Username or email cannot be blank")
        private String username;

        @NotBlank(message = "Password cannot be blank")
        private String password;
    }

    // Contul nou primește token abia după cod: răspunsul la înregistrare spune unde a plecat codul.
    public record VerificationResponse(UUID verificationId, String email) {}

    @Data
    public static class VerifyRequest {
        @NotNull(message = "Verification id cannot be blank")
        private UUID verificationId;

        @NotNull(message = "Code cannot be blank")
        @Pattern(regexp = "^\\d{6}$", message = "The code has 6 digits")
        private String code;
    }

    @Data
    public static class ResendCodeRequest {
        @NotNull(message = "Verification id cannot be blank")
        private UUID verificationId;
    }

    /** Pentru /auth/refresh și /auth/logout. Un token are 43 de caractere; limita oprește doar cererile uriașe. */
    @Data
    public static class RefreshRequest {
        @NotBlank(message = "Refresh token cannot be blank")
        @Size(max = 100, message = "Refresh token is too long")
        private String refreshToken;
    }

    @Data
    public static class DeleteAccountRequest {

        @NotBlank(message = "Password cannot be blank")
        private String password;
    }

    @Data
    public static class UserInfo {
        private String username;
        private String email;
    }

    @Data
    public static class AuthResponse {
        private String accessToken;
        private String refreshToken;
        private UserInfo user;
    }

    @Data
    public static class UserProfile {
        private String username;
        private String email;
        private String displayName;
        private String avatarUrl;
        private FacultyDto faculty;
        /** USER sau ADMIN. */
        private String role;
        /** Codurile facultăților pe care le moderează (de obicei niciuna). */
        private List<String> moderatorOf;
        /** Până când e suspendat (doar citire); null dacă nu e. 9999-12-31 = permanent. */
        private Instant suspendedUntil;
    }

    @Data
    public static class UpdateUserProfileRequest {
        // Limitele urmează coloanele accounts.display_name (50) și accounts.avatar_url (255).
        @Size(max = 50, message = "Display name must not exceed 50 characters")
        private String displayName;

        @Size(max = 255, message = "Avatar URL must not exceed 255 characters")
        private String avatarUrl;
    }

    @Data
    public static class UpdatePasswordRequest {
        @NotBlank(message = "Current password cannot be blank")
        private String currentPassword;

        @NotBlank(message = "New password cannot be blank")
        @ValidPassword
        private String newPassword;
    }
}
