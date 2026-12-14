package com.upbunify.exception;

/** Un cont raportează o postare sau un comentariu o singură dată (409 ALREADY_REPORTED). */
public class AlreadyReportedException extends RuntimeException {

    public AlreadyReportedException(String message) {
        super(message);
    }
}
