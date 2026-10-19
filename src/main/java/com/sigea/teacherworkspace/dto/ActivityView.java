package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;

import com.sigea.activities.ActivityStatus;

/**
 * An activity as the professor sees it: the task and its publication state. The field names are
 * part of the public API.
 */
public record ActivityView(Long id, String title, String description, LocalDate dueDate, ActivityStatus status) {
}
