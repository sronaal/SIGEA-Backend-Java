package com.sigea.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/refresh} and {@code POST /api/v1/auth/logout}: the opaque
 * refresh token the client received on login. The field name is part of the public API.
 */
public record RefreshRequest(@NotBlank @Size(max = 512) String refreshToken) {
}
