package com.sigea.auth.dto;

import java.time.Instant;

/**
 * Identity of the session, as the backend sees it: the scope of the role, the role, the
 * expiration of the token and the account behind it.
 */
public record SessionIdentity(String scope, String role, Instant expiresAt, AuthUserView user) {
}
