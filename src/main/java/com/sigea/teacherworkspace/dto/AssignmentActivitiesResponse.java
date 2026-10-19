package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/assignments/{id}/activities}: every activity of the assignment,
 * drafts included. The field names are part of the public API.
 */
public record AssignmentActivitiesResponse(Long assignmentId, List<ActivityView> activities) {
}
