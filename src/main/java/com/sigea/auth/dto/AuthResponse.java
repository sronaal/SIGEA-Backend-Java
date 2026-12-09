package com.sigea.auth.dto;

import java.time.Instant;

/**
 * Answer of a successful login or refresh: the session token, the scope of the role, the identity
 * of the account and the refresh token that renews the access token. The field names are part of
 * the public API.
 */
public record AuthResponse(String accessToken, String tokenType, String scope, String role, Instant expiresAt,
        String refreshToken, Instant refreshExpiresAt, AuthUserView user) {

    public static final String BEARER = "Bearer";
}
