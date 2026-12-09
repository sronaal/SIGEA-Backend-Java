package com.sigea.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Hashes the one-time codes with HMAC-SHA256 and a server side secret. The code never reaches
 * the database in plain text, and the secret lives outside the database, so a dump of
 * {@code codigos_otp} is useless to an attacker. The hash is deterministic (the same code always
 * produces the same digest) and the comparison is constant time.
 */
@Component
public class OtpHasher {

    static final String ALGORITHM = "HmacSHA256";

    private final SecretKey key;

    public OtpHasher(@Value("${OTP_HASH_SECRET}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("OTP_HASH_SECRET must be configured with a non-empty value");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    /** @return the hexadecimal HMAC-SHA256 digest of the code (64 characters) */
    public String hash(String code) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException failure) {
            throw new IllegalStateException("The OTP hash could not be computed", failure);
        }
    }

    /** Constant time check of a code against a stored digest. */
    public boolean matches(String code, String expectedHash) {
        if (expectedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(code).getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8));
    }

}
