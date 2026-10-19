package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /api/v1/submissions/{id}/grade}: the grade and the feedback of the
 * professor. The grade is between 0.0 and 5.0 with a single decimal. The field names are part of
 * the public API.
 */
public record GradeSubmissionRequest(
        @NotNull @DecimalMin("0.0") @DecimalMax("5.0") @Digits(integer = 1, fraction = 1) BigDecimal grade,
        @Size(max = 500) String feedback) {
}
