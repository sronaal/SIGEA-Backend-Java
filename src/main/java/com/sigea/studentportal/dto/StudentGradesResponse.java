package com.sigea.studentportal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.sigea.academic.AverageStatus;
import com.sigea.academic.GradeOrigin;
import com.sigea.activities.ActivityType;
import com.sigea.submissions.SubmissionStatus;

/**
 * Answer of {@code GET /api/v1/students/me/grades}: the general average and the breakdown by
 * subject. An ungraded item appears with a {@code null} grade and does not alter the provisional
 * average. The field names are part of the public API; the activity and breakdown fields were
 * added without renaming anything that already existed.
 */
public record StudentGradesResponse(BigDecimal generalAverage, AverageStatus averageStatus,
        List<SubjectView> subjects) {

    /**
     * @param grades the assessments of the subject, unchanged from the original contract
     * @param activities the published activities of the subject that carry weight
     * @param breakdown the same items grouped by origin and by activity type
     */
    public record SubjectView(String subject, BigDecimal average, AverageStatus averageStatus,
            List<GradeView> grades, List<ActivityGradeView> activities, BreakdownView breakdown) {
    }

    public record GradeView(Long assessmentId, String assessment, Integer weight, BigDecimal grade,
            Integer period, String feedback) {
    }

    public record ActivityGradeView(Long activityId, String activity, ActivityType type, Integer weight,
            BigDecimal grade, LocalDate dueDate, SubmissionStatus submissionStatus, Long submissionId) {
    }

    /** The subject seen by origin and by activity type. */
    public record BreakdownView(List<OriginBreakdown> byOrigin, List<TypeBreakdown> byType) {
    }

    /** @param weight sum of the weights of the items of that origin in the subject */
    public record OriginBreakdown(GradeOrigin origin, BigDecimal average, AverageStatus averageStatus, int weight) {
    }

    /** @param weight sum of the weights of the activities of that type in the subject */
    public record TypeBreakdown(ActivityType type, BigDecimal average, AverageStatus averageStatus, int weight) {
    }

}
