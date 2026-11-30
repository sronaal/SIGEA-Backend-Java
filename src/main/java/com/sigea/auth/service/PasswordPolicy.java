package com.sigea.auth.service;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.sigea.common.exception.ApiException;
import com.sigea.common.exception.GlobalExceptionHandler;

/**
 * The password policy of the application: a minimum length and the 72-byte limit of BCrypt, which
 * counts bytes and not characters. A longer password is rejected instead of being silently
 * truncated by the encoder.
 */
@Component
public class PasswordPolicy {

    /** BCrypt only takes the first 72 bytes of a password. */
    public static final int MAX_PASSWORD_BYTES = 72;

    private final int minLength;

    public PasswordPolicy(@Value("${sigea.auth.min-password-length:8}") int minLength) {
        this.minLength = minLength;
    }

    /** @return {@code true} when the password satisfies the policy */
    public boolean isAcceptable(String password) {
        if (password == null || password.length() < minLength) {
            return false;
        }
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }

    /**
     * @throws ApiException a 400 {@code VALIDATION_ERROR} when the password does not satisfy the
     *         policy. The check never depends on the account, so it reveals nothing about it.
     */
    public void validate(String password) {
        if (password == null || password.length() < minLength) {
            throw new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR,
                    "password: must be at least " + minLength + " characters long");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR,
                    "password: must be at most " + MAX_PASSWORD_BYTES + " bytes long");
        }
    }

}
