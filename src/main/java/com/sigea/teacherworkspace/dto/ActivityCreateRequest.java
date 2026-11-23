package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;

import com.sigea.activities.ActivityStatus;
import com.sigea.activities.ActivityType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/assignments/{id}/activities}: the task the professor creates for its
 * own assignment. The field names are part of the public API.
 *
 * <p>{@code type} is optional for backwards compatibility and defaults to {@link ActivityType#TAREA};
 * {@code weight} is optional and only meaningful once the assignment has a weighting budget.</p>
 */
public record ActivityCreateRequest(
        @NotBlank @Size(max = 150) String title,
        String description,
        @NotNull LocalDate dueDate,
        @NotNull ActivityStatus status,
        ActivityType type,
        @Min(0) @Max(100) Integer weight) {
}
