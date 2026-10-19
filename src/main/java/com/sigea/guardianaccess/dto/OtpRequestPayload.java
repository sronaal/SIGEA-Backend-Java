package com.sigea.guardianaccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.sigea.students.DocumentType;

/**
 * Body of {@code POST /api/v1/guardian-access/request}: the identity document of the student the
 * guardian wants to access. A malformed body is rejected with 400 before any lookup happens, and
 * the rejection is the same for every document.
 */
public record OtpRequestPayload(
        @NotNull(message = "tipoDocumento is required") DocumentType tipoDocumento,
        @NotBlank(message = "numeroDocumento is required")
        @Size(max = 20, message = "numeroDocumento must have at most 20 characters") String numeroDocumento) {
}
