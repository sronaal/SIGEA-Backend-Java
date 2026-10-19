package com.sigea.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signing material and codecs of the guardian-access session tokens: HS256 with a symmetric secret
 * taken from {@code JWT_SECRET}. The secret is mandatory and must be at least 32 bytes long, so a
 * weak or missing value fails the startup instead of silently producing forgeable tokens.
 */
@Configuration
public class JwtConfig {

    /** Minimum length in bytes of the HMAC secret (HS256 requires a 256-bit key). */
    public static final int MIN_SECRET_BYTES = 32;

    static final String SECRET_PROPERTY = "JWT_SECRET";

    @Bean
    SecretKey jwtSecretKey(@Value("${" + SECRET_PROPERTY + "}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(SECRET_PROPERTY + " must be configured with a non-empty value");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(SECRET_PROPERTY + " must be at least " + MIN_SECRET_BYTES
                    + " bytes long (actual: " + keyBytes.length + ")");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

}
