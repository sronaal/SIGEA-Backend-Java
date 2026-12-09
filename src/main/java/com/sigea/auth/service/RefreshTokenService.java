package com.sigea.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.auth.RefreshToken;
import com.sigea.auth.repository.RefreshTokenRepository;
import com.sigea.common.exception.ApiException;

/**
 * Issues, rotates and revokes the opaque refresh tokens of the application session. The access
 * token stays short lived; the refresh token is the only credential that outlives it, so this
 * service is the single place that can turn a session back into a fresh access token.
 *
 * <p>The raw token is a 256-bit random value returned to the client once. Only its SHA-256 hex
 * digest is stored, so the database never holds a usable credential. Every refresh rotates the
 * token: the presented row is revoked and a new one is stored in the same transaction, so a
 * replayed token is rejected.
 */
@Service
public class RefreshTokenService {

    static final String INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN";
    private static final String INVALID_REFRESH_TOKEN_MESSAGE = "The refresh token is not valid.";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final long refreshExpirationMs;

    public RefreshTokenService(RefreshTokenRepository repository,
            @Value("${sigea.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs) {
        this.repository = repository;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /** A freshly minted refresh token: the raw value to return and the instant it expires. */
    public record Issued(String token, Instant expiresAt) {
    }

    /**
     * Stores a new refresh token for the account.
     *
     * @return the raw token and its expiration; only the hash is persisted
     */
    @Transactional
    public Issued issue(Long usuarioId) {
        String raw = newToken();
        Instant expiresAt = Instant.now().plusMillis(refreshExpirationMs);
        LocalDateTime expires = LocalDateTime.ofInstant(expiresAt, ZoneId.systemDefault());
        repository.save(new RefreshToken(usuarioId, hash(raw), expires, LocalDateTime.now()));
        return new Issued(raw, expiresAt);
    }

    /**
     * Validates and burns the presented token, which is the rotation step.
     *
     * @return the id of the account the token belonged to
     * @throws ApiException a 401 {@code INVALID_REFRESH_TOKEN} when the token is unknown, revoked
     *         or expired
     */
    @Transactional
    public Long consume(String rawToken) {
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(this::invalidToken);
        if (token.isRevocado() || token.getExpiraEn().isBefore(LocalDateTime.now())) {
            throw invalidToken();
        }
        token.revoke();
        repository.save(token);
        return token.getUsuarioId();
    }

    /** Revokes a token when it exists. Logout is idempotent and never reveals whether it existed. */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
    }

    private ApiException invalidToken() {
        return new ApiException(HttpStatus.UNAUTHORIZED, INVALID_REFRESH_TOKEN, INVALID_REFRESH_TOKEN_MESSAGE);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException failure) {
            throw new IllegalStateException("The refresh token could not be hashed", failure);
        }
    }

}
