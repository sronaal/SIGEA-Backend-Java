package com.sigea.studentportal.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/activities/{id}/submissions}: the content and/or the file reference
 * of the delivery. At least one of the two is required. The field names are part of the public
 * API.
 */
public record SubmissionCreateRequest(String contenido, @Size(max = 255) String archivoRef) {

    @AssertTrue(message = "At least one of contenido or archivoRef is required.")
    public boolean isContentProvided() {
        return (contenido != null && !contenido.isBlank()) || (archivoRef != null && !archivoRef.isBlank());
    }

}
