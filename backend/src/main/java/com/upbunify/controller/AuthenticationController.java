package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.AccountDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.mapper.AccountMapper;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.service.AccountService;
import com.upbunify.service.AuthenticationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final JwtTokenProvider jwtTokenProvider;
    private final AccountService accountService;
    private final AccountMapper accountMapper;
    private final AuthenticationService authenticationService;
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
    @RateLimit(requests = 60)
    @PostMapping("/register")
    public ResponseEntity<AccountDto.AuthResponse> register(
            @Valid @RequestBody AccountDto.RegistrationRequest registrationRequest) {
        LOGGER.info("Registration attempt for username: {}", registrationRequest.getUsername());

        Account account = accountService.registerAccount(registrationRequest);

        UserDetails userDetails = new CustomUserDetails(account);
        String jwt = jwtTokenProvider.generateToken(userDetails);
        AccountDto.AuthResponse authResponse = accountMapper.toAuthResponse(account, jwt);

        LOGGER.info("Registration successful for username: {}", account.getUsername());
        return ResponseEntity.ok(authResponse);
    }
}
