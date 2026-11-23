package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;

import com.sigea.activities.ActivityStatus;
import com.sigea.activities.ActivityType;

/**
 * An activity as the professor sees it: the task, its publication state, its pedagogical type and
 * its configurable weight. The field names are part of the public API.
 */
public record ActivityView(Long id, String title, String description, LocalDate dueDate, ActivityStatus status,
        ActivityType type, Integer weight) {
}