package com.sigea.auth;

import java.time.Instant;

/**
 * A minted guardian session: the signed token and the instant it expires.
 */
public record SessionToken(String value, Instant expiresAt) {
}
