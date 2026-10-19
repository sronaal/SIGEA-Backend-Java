package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;

import com.sigea.activities.ActivityStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/assignments/{id}/activities}: the task the professor creates for its
 * own assignment. The field names are part of the public API.
 */
public record ActivityCreateRequest(
        @NotBlank @Size(max = 150) String title,
        String description,
        @NotNull LocalDate dueDate,
        @NotNull ActivityStatus status) {
}
