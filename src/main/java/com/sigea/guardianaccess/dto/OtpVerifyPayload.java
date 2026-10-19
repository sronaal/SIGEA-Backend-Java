package com.sigea.guardianaccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.sigea.students.DocumentType;

/**
 * Body of {@code POST /api/v1/guardian-access/verify}: the identity document of the student and
 * the received one-time code.
 */
public record OtpVerifyPayload(
        @NotNull(message = "tipoDocumento is required") DocumentType tipoDocumento,
        @NotBlank(message = "numeroDocumento is required")
        @Size(max = 20, message = "numeroDocumento must have at most 20 characters") String numeroDocumento,
        @NotBlank(message = "codigo is required")
        @Pattern(regexp = "\\d{6}", message = "codigo must have exactly 6 digits") String codigo) {
}
