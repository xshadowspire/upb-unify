package com.upbunify.exception;

/** Cod greșit (INVALID_CODE) sau care nu mai merge (CODE_EXPIRED); ajunge la client ca 400 cu acest code. */
public class VerificationCodeException extends RuntimeException {

    private final String code;

    public VerificationCodeException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
