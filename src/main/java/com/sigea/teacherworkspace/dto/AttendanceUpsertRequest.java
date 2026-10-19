package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/v1/assignments/{id}/attendance}: the session date and one state per
 * student. The field names are part of the public API.
 */
public record AttendanceUpsertRequest(
        @NotNull LocalDate date,
        @NotEmpty List<@Valid @NotNull AttendanceRecordRequest> records) {
}
