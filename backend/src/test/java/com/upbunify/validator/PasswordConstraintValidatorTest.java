package com.upbunify.validator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

public class PasswordConstraintValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"Parola12", "Examen2026!", "Sesiune ăîș 9"})
    public void acceptsPasswordsWithAnUppercaseLetterAndADigit(String password) {
        assertNull(PasswordConstraintValidator.problem(password));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Parola1", "parola123", "PAROLAabc", "aaaaaaaa"})
    public void rejectsShortPasswordsOrMissingUppercaseOrDigit(String password) {
        assertNotNull(PasswordConstraintValidator.problem(password));
    }

    @Test
    public void limitsTheLengthToWhatBcryptReads() {
        assertNull(PasswordConstraintValidator.problem("A1" + "a".repeat(62)));
        assertEquals("Password must not exceed 64 characters",
                PasswordConstraintValidator.problem("A1" + "a".repeat(63)));
        // 40 characters, but 78 bytes: BCrypt would ignore the end.
        assertNotNull(PasswordConstraintValidator.problem("A1" + "ș".repeat(38)));
    }
}
