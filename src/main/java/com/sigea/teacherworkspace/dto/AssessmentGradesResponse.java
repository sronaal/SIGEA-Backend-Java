package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/assessments/{id}/grades}: the actively enrolled students of the
 * group with their grade in the assessment, or {@code null} when the student has none. The field
 * names are part of the public API.
 */
public record AssessmentGradesResponse(Long assessmentId, List<GradeRecordView> records) {
}
