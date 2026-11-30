package com.sigea.auth.dto;

import java.time.Instant;

/**
 * Answer of a successful login: the session token, the scope of the role and the identity of the
 * account. The field names are part of the public API.
 */
public record AuthResponse(String accessToken, String tokenType, String scope, String role, Instant expiresAt,
        AuthUserView user) {

    public static final String BEARER = "Bearer";
}
