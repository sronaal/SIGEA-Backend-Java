package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/assignments/{id}/assessments}: every assessment of the assignment
 * and the accumulated weight of the active ones. The accumulated weight is aggregated in SQL and
 * never derived from the returned list. The field names are part of the public API.
 */
public record AssignmentAssessmentsResponse(Long assignmentId, int accumulatedWeight,
        List<AssessmentView> assessments) {
}
