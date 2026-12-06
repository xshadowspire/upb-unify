package com.upbunify.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class PasswordConstraintValidator implements ConstraintValidator<ValidPassword, String> {

    static final int MIN_LENGTH = 8;
    static final int MAX_LENGTH = 64;
    // BCrypt reads only the first 72 bytes: two longer passwords that start the same would both work.
    // A letter like ă or ș takes 2 bytes, so a password with many of them can be under 64 characters and still be cut.
    static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) {
            return false;
        }
        String problem = problem(password);
        if (problem == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(problem).addConstraintViolation();
        return false;
    }

    /** @return what is wrong with the password, or null if it is fine */
    static String problem(String password) {
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            return "Password must be at least " + MIN_LENGTH + " characters";
        }
        if (length > MAX_LENGTH) {
            return "Password must not exceed " + MAX_LENGTH + " characters";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "Password is too long: letters like ă or ș count double, use fewer of them";
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            return "Password must contain an uppercase letter";
        }
        if (password.chars().noneMatch(Character::isDigit)) {
            return "Password must contain a digit";
        }
        return null;
    }
}
