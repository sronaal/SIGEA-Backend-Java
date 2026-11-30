package com.sigea.auth;

import com.sigea.auth.service.PasswordPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Unit test of the password policy: the minimum length and the 72-byte limit of BCrypt, which
 * counts bytes and not characters.
 */
class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(8);

    @Test
    void aStrongEnoughPasswordIsAccepted() {
        assertThat(policy.isAcceptable("Sigea#2026")).isTrue();
    }

    @Test
    void aShortPasswordIsRejected() {
        assertThat(policy.isAcceptable("corta1")).isFalse();
        assertThatThrownBy(() -> policy.validate("corta1"))
                .isInstanceOf(com.sigea.common.exception.ApiException.class)
                .satisfies(exception -> {
                    com.sigea.common.exception.ApiException apiException =
                            (com.sigea.common.exception.ApiException) exception;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiException.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });
    }

    @Test
    void aPasswordLongerThan72BytesIsRejected() {
        String multibyte = "á".repeat(37);

        assertThat(multibyte.length()).isLessThan(72);
        assertThat(policy.isAcceptable(multibyte)).isFalse();
    }

    @Test
    void aPasswordOfExactly72BytesIsAccepted() {
        assertThat(policy.isAcceptable("a".repeat(72))).isTrue();
    }

}
