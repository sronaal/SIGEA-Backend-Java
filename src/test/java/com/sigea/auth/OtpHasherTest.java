package com.sigea.auth;

import com.sigea.auth.service.OtpHasher;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OtpHasherTest {

    private final OtpHasher hasher = new OtpHasher("test-otp-hash-secret-value-with-at-least-32-bytes");

    @Test
    void hashIsHexadecimalAndDoesNotContainTheCode() {
        String hash = hasher.hash("123456");

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(hash).doesNotContain("123456");
    }

    @Test
    void hashIsDeterministic() {
        assertThat(hasher.hash("123456")).isEqualTo(hasher.hash("123456"));
    }

    @Test
    void differentCodesProduceDifferentHashes() {
        assertThat(hasher.hash("123456")).isNotEqualTo(hasher.hash("654321"));
    }

    @Test
    void matchesAcceptsTheRightCodeOnly() {
        String hash = hasher.hash("123456");

        assertThat(hasher.matches("123456", hash)).isTrue();
        assertThat(hasher.matches("654321", hash)).isFalse();
        assertThat(hasher.matches("123456", null)).isFalse();
    }

    @Test
    void aBlankSecretIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new OtpHasher(" "))
                .isInstanceOf(IllegalStateException.class);
    }

}
