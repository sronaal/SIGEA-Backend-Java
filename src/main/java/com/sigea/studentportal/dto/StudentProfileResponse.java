package com.sigea.studentportal.dto;

/**
 * Answer of {@code GET /api/v1/students/me}: the identity of the student and its active
 * enrollment. The field names are part of the public API.
 */
public record StudentProfileResponse(Long id, String nombres, String apellidos, String tipoDocumento,
        String numeroDocumento, String correoInstitucional, EnrollmentView enrollment) {

    /** The active enrollment; every field is {@code null} when the student has none. */
    public record EnrollmentView(Integer academicYear, String grade, String group, Integer period) {
    }

}
