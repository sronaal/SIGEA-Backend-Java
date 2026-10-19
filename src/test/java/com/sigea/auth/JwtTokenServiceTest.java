package com.sigea.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtTokenServiceTest {

    private JwtDecoder decoder;
    private JwtTokenService tokenService;

    @BeforeEach
    void setUp() {
        SecretKey key = new SecretKeySpec(
                "a-valid-test-secret-with-more-than-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        tokenService = new JwtTokenService(encoder, "sigea", 900_000L);
    }

    @Test
    void theTokenCarriesTheMinimalClaims() {
        Jwt jwt = decoder.decode(tokenService.mint(42L, 9L).value());

        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(String.valueOf(jwt.getClaim(JwtTokenService.GUARDIAN_ID_CLAIM))).isEqualTo("9");
        assertThat(jwt.getClaimAsString("scope")).isEqualTo(JwtTokenService.GUARDIAN_SCOPE);
        assertThat(jwt.getIssuer()).hasToString("sigea");
        assertThat(jwt.getIssuedAt()).isNotNull();
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void theTokenDoesNotCarryPersonalData() {
        Jwt jwt = decoder.decode(tokenService.mint(42L, 9L).value());

        assertThat(jwt.getClaims()).doesNotContainKeys("documento", "numeroDocumento", "correo", "codigo", "hash");
    }

    @Test
    void theSessionExpiresWithTheConfiguredShortTtl() {
        SessionToken session = tokenService.mint(42L, 9L);
        Jwt jwt = decoder.decode(session.value());

        assertThat(jwt.getExpiresAt()).isEqualTo(session.expiresAt());
        assertThat(session.expiresAt()).isBefore(Instant.now().plusSeconds(3600));
    }

}
