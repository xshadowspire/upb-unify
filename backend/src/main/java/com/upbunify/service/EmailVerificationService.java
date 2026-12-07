package com.upbunify.service;

import com.upbunify.exception.RateLimitExceededException;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.exception.VerificationCodeException;
import com.upbunify.model.Account;
import com.upbunify.model.EmailVerification;
import com.upbunify.repository.EmailVerificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Codul de 6 cifre care confirmă adresa UPB: expiră în 15 minute, 5 încercări, unul nou cel mult o dată pe minut.
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    static final short MAX_ATTEMPTS = 5;
    static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository verificationRepository;
    private final MailSender mailSender;
    private final PasswordEncoder passwordEncoder;

    /**
     * Trimite un cod nou pe emailul contului. Dacă unul a plecat în ultimul minut, îl păstrează pe acela
     * (altfel fiecare login ar trimite câte un email).
     * @return verificationId, cu care clientul citește Inbox-ul demo și trimite codul
     */
    @Transactional
    public UUID start(Account account) {
        EmailVerification verification = verificationRepository.findByAccountId(account.getId())
                .orElseGet(() -> new EmailVerification(UUID.randomUUID(), account));
        if (verification.getSentAt() == null || !sentInTheLastMinute(verification)) {
            sendNewCode(verification);
        }
        return verification.getId();
    }

    /** @throws RateLimitExceededException dacă ultimul cod a plecat acum mai puțin de un minut */
    @Transactional
    public void resend(UUID verificationId) {
        EmailVerification verification = find(verificationId);
        if (sentInTheLastMinute(verification)) {
            throw new RateLimitExceededException("Wait a minute before asking for a new code.");
        }
        sendNewCode(verification);
    }

    /**
     * Confirmă emailul și șterge codul. O încercare greșită rămâne numărată, deci nu anulăm tranzacția pentru ea.
     * @return contul, acum verificat
     */
    @Transactional(noRollbackFor = VerificationCodeException.class)
    public Account verify(UUID verificationId, String code) {
        EmailVerification verification = find(verificationId);
        if (verification.getExpiresAt().isBefore(Instant.now())) {
            throw new VerificationCodeException("CODE_EXPIRED", "This code has expired. Ask for a new one.");
        }
        // Încercarea se numără înainte de comparare, ca 5 cereri în paralel să nu primească fiecare câte 5.
        if (verificationRepository.useAttempt(verificationId, MAX_ATTEMPTS) == 0) {
            throw new VerificationCodeException("CODE_EXPIRED", "Too many wrong codes. Ask for a new one.");
        }
        if (!passwordEncoder.matches(code, verification.getCodeHash())) {
            int left = MAX_ATTEMPTS - verification.getAttempts() - 1;
            if (left <= 0) {
                throw new VerificationCodeException("CODE_EXPIRED", "Too many wrong codes. Ask for a new one.");
            }
            throw new VerificationCodeException("INVALID_CODE",
                    "Wrong code. You have " + left + (left == 1 ? " try" : " tries") + " left.");
        }
        Account account = verification.getAccount();
        account.setEmailVerifiedAt(Instant.now());
        verificationRepository.delete(verification);
        return account;
    }

    private EmailVerification find(UUID verificationId) {
        return verificationRepository.findById(verificationId)
                .orElseThrow(() -> new ResourceNotFoundException("This code is no longer valid. Log in to get a new one."));
    }

    private static boolean sentInTheLastMinute(EmailVerification verification) {
        return verification.getSentAt().isAfter(Instant.now().minus(RESEND_COOLDOWN));
    }

    private void sendNewCode(EmailVerification verification) {
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        Instant now = Instant.now();
        verification.setCodeHash(passwordEncoder.encode(code));
        verification.setAttempts((short) 0);
        verification.setSentAt(now);
        verification.setExpiresAt(now.plus(CODE_LIFETIME));
        verificationRepository.save(verification);
        mailSender.send(verification.getId(), verification.getAccount().getEmail(),
                "Your UPB Unify code: " + code,
                "Your verification code is " + code + ".\n\n"
                        + "It expires in 15 minutes. If you did not create a UPB Unify account, ignore this email.");
    }
}
