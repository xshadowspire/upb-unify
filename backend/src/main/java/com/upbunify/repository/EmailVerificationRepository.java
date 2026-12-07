package com.upbunify.repository;

import com.upbunify.model.EmailVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmailVerificationRepository extends JpaRepository<EmailVerification, UUID> {

    Optional<EmailVerification> findByAccountId(Long accountId);

    // Un singur UPDATE: cereri trimise în paralel nu pot folosi împreună mai mult de maxAttempts încercări.
    @Modifying
    @Query("UPDATE EmailVerification v SET v.attempts = v.attempts + 1 WHERE v.id = :id AND v.attempts < :maxAttempts")
    int useAttempt(@Param("id") UUID id, @Param("maxAttempts") short maxAttempts);
}
