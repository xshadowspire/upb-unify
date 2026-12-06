package com.upbunify.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.upbunify.dto.AccountDto.LoginRequest;
import com.upbunify.exception.RateLimitExceededException;
import com.upbunify.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 *  Handles operations with JWT authentication tokens
 */
@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private static final int MAX_FAILED_LOGINS = 10;

    private final AuthenticationManager authenticationManager;

    // Limita pe IP nu ajunge: cineva cu multe IP-uri ar putea ghici la nesfârșit parola unui singur cont.
    // shortcut: numărat în memoria procesului, bun cât rulează un singur backend; cu mai multe, mută-l în baza de date.
    // shortcut: cheia e ce s-a tastat, deci username-ul și emailul aceluiași cont au câte 10 încercări (20 în total);
    // dacă vrei exact 10, rezolvă întâi contul și numără după id.
    private final Cache<String, Integer> failedLogins = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(15))
            .maximumSize(10_000)
            .build();

    /**
     * Returns an Authentication object for a logged-in user
     * @param loginRequest LoginRequest object with username and password fields
     * @return Authentication object
     * @throws RateLimitExceededException after 10 wrong passwords for the same account in 15 minutes
     */
    public Authentication getAuthentication(LoginRequest loginRequest) {
        // trim() ca la căutarea după email: altfel „ ana@...” cu spații în față ar fi alt contor pentru același cont.
        String account = loginRequest.getUsername().trim().toLowerCase(Locale.ROOT);
        Integer failures = failedLogins.getIfPresent(account);
        if (failures != null && failures >= MAX_FAILED_LOGINS) {
            throw new RateLimitExceededException("Too many wrong passwords for this account. Try again in 15 minutes.");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequest.getUsername(),
                            loginRequest.getPassword()
                    )
            );
            failedLogins.invalidate(account);
            return authentication;
        } catch (BadCredentialsException exception) {
            failedLogins.asMap().merge(account, 1, Integer::sum);
            throw exception;
        }
    }

    /**
     * Returns authenticated user's username from Security context or null if user is not logged in
     * @return String with authenticated user's username
     */
    public String currentUsernameOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        return authentication.getName();
    }

    /**
     * Returns authenticated user's username and throws an UnauthorizedException if username is null
     * @return String with authenticated user's username
     * @throws UnauthorizedException if the username is null
     */
    public String requireAuthenticatedUsername() {
        String username = currentUsernameOrNull();
        if (username == null) {
            throw new UnauthorizedException("User not authenticated");
        }
        return username;
    }
}
