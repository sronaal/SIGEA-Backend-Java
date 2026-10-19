package com.sigea.teacherworkspace.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/v1/assessments/{id}/grades}: the grades of a group in a single batch.
 * A student may appear at most once. The field names are part of the public API.
 */
public record GradeBatchRequest(
        @NotEmpty List<@Valid @NotNull GradeRecordRequest> records) {
}
