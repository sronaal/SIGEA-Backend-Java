package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;

import com.sigea.activities.ActivityType;

/**
 * The activity header of the deliveries list: enough to render the panel without repeating the
 * whole activity. The field names are part of the public API.
 */
public record ActivityHeaderView(Long id, String title, LocalDate dueDate, ActivityType type) {
}
