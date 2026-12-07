package com.upbunify.exception;

import java.util.UUID;

/** Parola e bună, dar contul n-a confirmat emailul: clientul merge la /verify cu verificationId-ul de aici. */
public class EmailNotVerifiedException extends RuntimeException {

    private final UUID verificationId;
    private final String email;

    public EmailNotVerifiedException(UUID verificationId, String email) {
        super("Confirm your email first: enter the code we sent to " + email + ".");
        this.verificationId = verificationId;
        this.email = email;
    }

    public UUID getVerificationId() {
        return verificationId;
    }

    public String getEmail() {
        return email;
    }
}
