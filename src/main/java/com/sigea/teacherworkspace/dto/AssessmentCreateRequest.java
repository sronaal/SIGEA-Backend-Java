package com.sigea.teacherworkspace.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/assignments/{id}/assessments}: the assessment the professor creates
 * for its own assignment. The weight is a percentage between 0 and 100. The field names are part
 * of the public API.
 */
public record AssessmentCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull @Min(0) @Max(100) Integer weight,
        @NotNull @Min(1) Integer period) {
}
