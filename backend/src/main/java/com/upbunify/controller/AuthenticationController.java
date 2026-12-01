package com.upbunify.controller;

import com.upbunify.annotation.RateLimit;
import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.AccountDto;
import com.upbunify.dto.ApiResponse;
import com.upbunify.dto.DeleteAccountResponse;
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

import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final JwtTokenProvider jwtTokenProvider;
    private final AccountService accountService;
    private final AccountMapper accountMapper;
    private final AuthenticationService authenticationService;
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationController.class);

    @RateLimit
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AccountDto.AuthResponse>> login(
            @Valid @RequestBody AccountDto.LoginRequest loginRequest, TimeZone timeZone) {
        LOGGER.info("Login attempt for username: {}", loginRequest.getUsername());

        Authentication authentication = authenticationService.getAuthentication(loginRequest);

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String jwt = jwtTokenProvider.generateToken(userDetails);

        Account account = accountService.getByUsername(loginRequest.getUsername());
        AccountDto.AuthResponse authResponse = accountMapper.toAuthResponse(account, jwt);

        LOGGER.info("Login successful for username: {}", loginRequest.getUsername());
        return ResponseEntity.ok(ApiResponse.success(authResponse));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AccountDto.UserProfile>> getCurrentUser() {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("GET /auth/me request received for username: {}", username);

        AccountDto.UserProfile userProfile = accountService.getCurrentUserProfile(username);

        LOGGER.info("GET /auth/me request successful for username: {}", username);
        return ResponseEntity.ok(ApiResponse.success(userProfile));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<AccountDto.UserProfile>> updateCurrentUser(
            @Valid @RequestBody AccountDto.UpdateUserProfileRequest request) {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /auth/me request received for username: {} with request: {}", username, request);

        AccountDto.UserProfile userProfile = accountService.updateUserProfile(username, request);

        LOGGER.info("PUT /auth/me request successful for username: {}", username);
        return ResponseEntity.ok(ApiResponse.success(userProfile));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<DeleteAccountResponse>> deleteUser(
            @Valid @RequestBody AccountDto.DeleteAccountRequest request) {

        String username = authenticationService.requireAuthenticatedUsername();
        accountService.deleteAccount(username, request.getPassword());

        return ResponseEntity.ok(ApiResponse.success(new DeleteAccountResponse(true, "Account deleted successfully")));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<String>> changePassword(
            @Valid @RequestBody AccountDto.UpdatePasswordRequest request) {
        String username = authenticationService.requireAuthenticatedUsername();
        LOGGER.info("PUT /auth/me/password request received for username: {}", username);

        accountService.changePassword(username, request);

        LOGGER.info("PUT /auth/me/password request successful for username: {}", username);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
    }

    @RateLimit()
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AccountDto.AuthResponse>> register(
            @Valid @RequestBody AccountDto.RegistrationRequest registrationRequest) {
        LOGGER.info("Registration attempt for username: {}", registrationRequest.getUsername());

        Account account = accountService.registerAccount(registrationRequest);

        UserDetails userDetails = new CustomUserDetails(account);
        String jwt = jwtTokenProvider.generateToken(userDetails);
        AccountDto.AuthResponse authResponse = accountMapper.toAuthResponse(account, jwt);

        LOGGER.info("Registration successful for username: {}", account.getUsername());
        return ResponseEntity.ok(ApiResponse.success(authResponse));
    }
}
