package com.upbunify.service;

import com.upbunify.exception.UnauthorizedException;
import com.upbunify.model.Account;
import com.upbunify.model.RefreshToken;
import com.upbunify.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh token-urile: opace, 14 zile, folosite o singură dată. Fiecare reînnoire întoarce un token nou,
 * iar cel vechi rămâne marcat folosit până expiră, ca o a doua folosire (un token furat) să fie recunoscută.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    static final Duration LIFETIME = Duration.ofDays(14);
    static final Duration REUSE_GRACE = Duration.ofMinutes(1);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenService.class);

    private final RefreshTokenRepository refreshTokenRepository;

    public record Session(Account account, String refreshToken) {
    }

    /** Un token nou pentru cont, întors în clar o singură dată. */
    @Transactional
    public String issue(Account account) {
        Instant now = Instant.now();
        // Fără job de curățenie: rândurile expirate ale contului pleacă la următorul login al lui.
        refreshTokenRepository.deleteExpiredForAccount(account.getId(), now);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(new RefreshToken(hash(token), account, now, now.plus(LIFETIME)));
        return token;
    }

    /**
     * Schimbă tokenul pe unul nou. Un token folosit din nou la peste un minut înseamnă că și altcineva îl are,
     * deci toate sesiunile contului se închid; ștergerea trebuie să rămână și după excepție.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Session rotate(String token) {
        String hash = hash(token);
        RefreshToken stored = refreshTokenRepository.findWithAccount(hash)
                .orElseThrow(RefreshTokenService::sessionEnded);
        Account account = stored.getAccount();
        Instant now = Instant.now();
        if (refreshTokenRepository.markUsed(hash, now) == 0) {
            if (!stored.getExpiresAt().isAfter(now)) {
                throw sessionEnded();
            }
            // Serverul a dat tokenul nou, dar browserul nu l-a primit (F5 în timpul cererii, Wi-Fi pierdut):
            // în primul minut cererea repetată e a lui, nu a unui hoț. usedAt e null când ambele cereri au venit deodată.
            if (stored.getUsedAt() == null || stored.getUsedAt().isAfter(now.minus(REUSE_GRACE))) {
                return new Session(account, issue(account));
            }
            LOGGER.warn("Refresh token used again for account {}: closing all its sessions", account.getId());
            refreshTokenRepository.deleteAllForAccount(account.getId());
            throw sessionEnded();
        }
        return new Session(account, issue(account));
    }

    /** Logout: tokenul nu mai poate fi folosit. Un token necunoscut nu e o eroare. */
    @Transactional
    public void revoke(String token) {
        refreshTokenRepository.deleteByHash(hash(token));
    }

    private static UnauthorizedException sessionEnded() {
        return new UnauthorizedException("Your session has ended. Please log in again.");
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is missing from the JVM", exception);
        }
    }
}
