package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/activities/{id}/submissions}: the activity and its deliveries. The
 * field names are part of the public API.
 */
public record ActivitySubmissionsResponse(ActivityHeaderView activity, List<SubmissionView> submissions) {
}
