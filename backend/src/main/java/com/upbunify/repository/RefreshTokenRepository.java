package com.upbunify.repository;

import com.upbunify.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    /** Cu contul încărcat: din el se face access token-ul, după ce tranzacția s-a închis. */
    @Query("SELECT t FROM RefreshToken t JOIN FETCH t.account WHERE t.tokenHash = :hash")
    Optional<RefreshToken> findWithAccount(@Param("hash") String hash);

    // Un singur UPDATE: din două cereri simultane cu același token, doar una primește 1.
    @Modifying
    @Query("UPDATE RefreshToken t SET t.usedAt = :now WHERE t.tokenHash = :hash AND t.usedAt IS NULL AND t.expiresAt > :now")
    int markUsed(@Param("hash") String hash, @Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.tokenHash = :hash")
    void deleteByHash(@Param("hash") String hash);

    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.account.id = :accountId")
    void deleteAllForAccount(@Param("accountId") Long accountId);

    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.account.id = :accountId AND t.expiresAt <= :now")
    void deleteExpiredForAccount(@Param("accountId") Long accountId, @Param("now") Instant now);
}
