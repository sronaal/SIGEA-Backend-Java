package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code POST /api/v1/assessments/{id}/grades}: the assessment and the persisted grades.
 * The field names are part of the public API.
 */
public record GradeBatchResponse(Long assessmentId, List<GradeView> grades) {
}
