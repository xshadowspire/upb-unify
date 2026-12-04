package com.upbunify.config;

import com.upbunify.model.CustomUserDetails;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

@Component
public class JwtTokenProvider {

    // Fără valoare implicită: aplicația nu pornește dacă JWT_SECRET lipsește.
    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    private static final String ACCOUNT_ID_CLAIM = "uid";
    private static final String PASSWORD_CLAIM = "pwd";

    public String generateToken(UserDetails userDetails) {
        return generateToken(Map.of(
                ACCOUNT_ID_CLAIM, accountId(userDetails),
                PASSWORD_CLAIM, passwordFingerprint(userDetails)), userDetails);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        return Jwts
                .builder()
                .claims(extraClaims)
                .subject(userDetails.getUsername())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(getSignInKey())
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts
                .parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        // Ștergerea contului eliberează numele: fără id, un token vechi ar intra în contul nou cu același nume.
        final Long tokenAccountId = extractClaim(token, claims -> claims.get(ACCOUNT_ID_CLAIM, Long.class));
        final Integer tokenPassword = extractClaim(token, claims -> claims.get(PASSWORD_CLAIM, Integer.class));
        return username.equals(userDetails.getUsername())
                && Objects.equals(tokenAccountId, accountId(userDetails))
                && Objects.equals(tokenPassword, passwordFingerprint(userDetails))
                && !isTokenExpired(token);
    }

    private static Long accountId(UserDetails userDetails) {
        return ((CustomUserDetails) userDetails).getAccount().getId();
    }

    // Parola nouă are alt hash, deci un token vechi (de pe un calculator din laborator) nu mai trece.
    // Doar hashCode-ul hash-ului bcrypt: din token nu se poate afla nimic despre parolă.
    private static int passwordFingerprint(UserDetails userDetails) {
        return userDetails.getPassword().hashCode();
    }
}
