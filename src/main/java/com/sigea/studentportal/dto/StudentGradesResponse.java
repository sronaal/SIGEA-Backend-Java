package com.sigea.studentportal.dto;

import java.math.BigDecimal;
import java.util.List;

import com.sigea.academic.AverageStatus;

/**
 * Answer of {@code GET /api/v1/students/me/grades}: the general average and the breakdown by
 * subject. An ungraded assessment appears with a {@code null} grade and does not alter the
 * provisional average. The field names are part of the public API.
 */
public record StudentGradesResponse(BigDecimal generalAverage, AverageStatus averageStatus,
        List<SubjectView> subjects) {

    public record SubjectView(String subject, BigDecimal average, AverageStatus averageStatus,
            List<GradeView> grades) {
    }

    public record GradeView(Long assessmentId, String assessment, Integer weight, BigDecimal grade,
            Integer period, String feedback) {
    }

}
