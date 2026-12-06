package com.upbunify.exception;

/** Adresa nu e de student UPB: domeniul ei nu e în faculty_email_domains. */
public class EmailDomainNotAllowedException extends RuntimeException {
    public EmailDomainNotAllowedException(String message) {
        super(message);
    }
}
