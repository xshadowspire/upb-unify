package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.AccountDto;
import com.upbunify.exception.EmailNotVerifiedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.mapper.AccountMapper;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.service.AccountService;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final JwtTokenProvider jwtTokenProvider;
    private final AccountService accountService;
    private final AccountMapper accountMapper;
    private final AuthenticationService authenticationService;
    private final EmailVerificationService emailVerificationService;
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationController.class);

    // Limita e pe IP, iar într-un laborator toți studenții ies prin același IP (NAT): 60/min încap o sală întreagă.
    @RateLimit(requests = 60)
    @PostMapping("/login")
    public ResponseEntity<AccountDto.AuthResponse> login(
            @Valid @RequestBody AccountDto.LoginRequest loginRequest) {
        LOGGER.info("Login attempt for username: {}", loginRequest.getUsername());

        Authentication authentication = authenticationService.getAuthentication(loginRequest);

        // Contul vine din autentificare: numele tastat poate avea alte litere mari decât cel salvat.
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        Account account = userDetails.getAccount();
        // După parolă, nu în isEnabled(): Spring verifică isEnabled înaintea parolei, și atunci oricine
        // ar afla ce conturi n-au confirmat emailul și le-ar putea trimite coduri.
        if (account.getEmailVerifiedAt() == null) {
            throw new EmailNotVerifiedException(emailVerificationService.start(account), account.getEmail());
        }
        String jwt = jwtTokenProvider.generateToken(userDetails);
        AccountDto.AuthResponse authResponse = accountMapper.toAuthResponse(userDetails.getAccount(), jwt);

        LOGGER.info("Login successful for username: {}", loginRequest.getUsername());
        return ResponseEntity.ok(authResponse);
    }

    @GetMapping("/me")
    public ResponseEntity<AccountDto.UserProfile> getCurrentUser() {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("GET /auth/me request received for username: {}", username);

        AccountDto.UserProfile userProfile = accountService.getCurrentUserProfile(username);

        LOGGER.info("GET /auth/me request successful for username: {}", username);
        return ResponseEntity.ok(userProfile);
    }

    @PutMapping("/me")
    public ResponseEntity<AccountDto.UserProfile> updateCurrentUser(
            @Valid @RequestBody AccountDto.UpdateUserProfileRequest request) {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /auth/me request received for username: {} with request: {}", username, request);

        AccountDto.UserProfile userProfile = accountService.updateUserProfile(username, request);

        LOGGER.info("PUT /auth/me request successful for username: {}", username);
        return ResponseEntity.ok(userProfile);
    }

    // Both check the password with BCrypt: a stolen token must not get unlimited guesses.
    @RateLimit(requests = 5)
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteUser(
            @Valid @RequestBody AccountDto.DeleteAccountRequest request) {

        String username = authenticationService.requireAuthenticatedUsername();
        accountService.deleteAccount(username, request.getPassword());

        return ResponseEntity.noContent().build();
    }

    // Parola nouă invalidează toate tokenurile vechi; dispozitivul de pe care s-a schimbat primește unul nou.
    @RateLimit(requests = 5)
    @PutMapping("/me/password")
    public ResponseEntity<AccountDto.AuthResponse> changePassword(
            @Valid @RequestBody AccountDto.UpdatePasswordRequest request) {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /auth/me/password request received for username: {}", username);

        Account account = accountService.changePassword(username, request);
        String jwt = jwtTokenProvider.generateToken(new CustomUserDetails(account));

        LOGGER.info("PUT /auth/me/password request successful for username: {}", username);
        return ResponseEntity.ok(accountMapper.toAuthResponse(account, jwt));
    }

    // Limita e pe IP, iar într-un laborator toți studenții ies prin același IP (NAT): 60/min încap o sală întreagă.
    // Fără token aici: contul intră abia după codul trimis pe email (POST /auth/verify).
    // shortcut: un cont neconfirmat își ține numele și emailul; cine revine se loghează și primește alt cod.
    // Cu email real, adaugă un job care șterge conturile neconfirmate după o zi.
    @RateLimit(requests = 60)
    @PostMapping("/register")
    public ResponseEntity<AccountDto.VerificationResponse> register(
            @Valid @RequestBody AccountDto.RegistrationRequest registrationRequest) {
        LOGGER.info("Registration attempt for username: {}", registrationRequest.getUsername());

        Account account = accountService.registerAccount(registrationRequest);
        UUID verificationId = emailVerificationService.start(account);

        LOGGER.info("Registration successful for username: {}, waiting for the email code", account.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AccountDto.VerificationResponse(verificationId, account.getEmail()));
    }

    // 5 încercări pe cod opresc ghicitul; limita pe IP ține BCrypt-ul departe de cine trimite cereri în buclă.
    @RateLimit(requests = 30)
    @PostMapping("/verify")
    public ResponseEntity<AccountDto.AuthResponse> verify(@Valid @RequestBody AccountDto.VerifyRequest request) {
        Account account = emailVerificationService.verify(request.getVerificationId(), request.getCode());
        String jwt = jwtTokenProvider.generateToken(new CustomUserDetails(account));
        LOGGER.info("Email confirmed for username: {}", account.getUsername());
        return ResponseEntity.ok(accountMapper.toAuthResponse(account, jwt));
    }

    @RateLimit(requests = 30)
    @PostMapping("/resend-code")
    public ResponseEntity<Void> resendCode(@Valid @RequestBody AccountDto.ResendCodeRequest request) {
        emailVerificationService.resend(request.getVerificationId());
        return ResponseEntity.noContent().build();
    }
}
