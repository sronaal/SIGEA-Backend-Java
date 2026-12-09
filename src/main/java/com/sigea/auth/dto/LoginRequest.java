package com.sigea.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credentials of a login. The field names are part of the public API: the frontend sends
 * {@code correo} and {@code password}.
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String correo,
        @NotBlank @Size(min = 8, max = 72) String password) {
}
