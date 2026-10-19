package com.sigea.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

class JwtConfigTest {

    private static final String VALID_SECRET = "a-valid-test-secret-with-more-than-32-bytes";

    private final JwtConfig jwtConfig = new JwtConfig();

    @Test
    void aSecretShorterThan32BytesFailsTheStartup() {
        assertThatThrownBy(() -> jwtConfig.jwtSecretKey("a".repeat(31)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }

    @Test
    void aBlankSecretFailsTheStartup() {
        assertThatThrownBy(() -> jwtConfig.jwtSecretKey("  "))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSecretOf32BytesIsAccepted() {
        SecretKey key = jwtConfig.jwtSecretKey("a".repeat(32));

        assertThat(key.getAlgorithm()).isEqualTo("HmacSHA256");
        assertThat(key.getEncoded()).hasSize(32);
    }

    @Test
    void aTokenSignedWithTheSecretIsDecodedWithTheSameSecret() {
        SecretKey key = jwtConfig.jwtSecretKey(VALID_SECRET);
        JwtEncoder encoder = jwtConfig.jwtEncoder(key);
        JwtDecoder decoder = jwtConfig.jwtDecoder(key);

        Instant now = Instant.now();
        Jwt encoded = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("sigea").subject("42").issuedAt(now).expiresAt(now.plusSeconds(60))
                        .claim("scope", "GUARDIAN_READONLY").build()));

        Jwt decoded = decoder.decode(encoded.getTokenValue());

        assertThat(decoded.getSubject()).isEqualTo("42");
        assertThat(decoded.getClaimAsString("scope")).isEqualTo("GUARDIAN_READONLY");
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRejected() {
        JwtEncoder encoder = jwtConfig.jwtEncoder(jwtConfig.jwtSecretKey(VALID_SECRET));
        JwtDecoder decoder = jwtConfig.jwtDecoder(jwtConfig.jwtSecretKey("another-valid-test-secret-with-32-bytes"));

        Instant now = Instant.now();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("sigea").subject("42").issuedAt(now).expiresAt(now.plusSeconds(60))
                        .build())).getTokenValue();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(RuntimeException.class);
    }

}
