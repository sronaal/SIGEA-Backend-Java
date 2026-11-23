package com.sigea.studentportal.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /api/v1/students/me/deliveries/{submissionId}}: the part of the delivery the
 * student wants to update. A {@code null} field keeps its current value, and at least one of the
 * two must be provided. The field names are part of the public API.
 */
public record SubmissionUpdateRequest(String contenido, @Size(max = 255) String archivoRef) {

    @AssertTrue(message = "At least one of contenido or archivoRef is required.")
    public boolean isContentProvided() {
        return (contenido != null && !contenido.isBlank()) || (archivoRef != null && !archivoRef.isBlank());
    }

}
