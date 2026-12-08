package com.sigea.guardianaccess.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.sigea.academic.GradeOrigin;

/**
 * Frozen response contract of {@code GET /api/v1/guardian-access/profile}. The field names are
 * part of the public API and must not change: the frontend renders them as they are. The
 * {@code subjects} list was added without renaming anything that already existed.
 */
public record GuardianProfileResponse(StudentView student, EnrollmentView enrollment, MetricsView metrics,
        List<ActivityView> activities, List<SubjectView> subjects, SessionView session) {

    public record StudentView(String firstName, String lastName, String documentType, String documentNumber) {
    }

    public record EnrollmentView(Integer academicYear, String grade, String group, Integer period) {
    }

    public record MetricsView(BigDecimal generalAverage, AverageStatus averageStatus,
            Integer attendancePercentage, AttendanceStatus attendanceStatus) {
    }

    public record ActivityView(String subject, String title, LocalDate dueDate, String status) {
    }

    /**
     * The academic detail of one subject, computed with the same rule as the professor gradebook
     * and the student portal.
     *
     * @param grades the assessments and the weighted activities of the subject, in reading order
     */
    public record SubjectView(String subject, BigDecimal average, AverageStatus averageStatus,
            List<GradeView> grades) {
    }

    /**
     * One gradeable item of a subject.
     *
     * @param origin {@code EVALUACION} or {@code ACTIVIDAD}
     * @param dueDate due date of an activity, {@code null} for an assessment
     * @param submissionStatus delivery state of an activity, {@code null} for an assessment
     */
    public record GradeView(GradeOrigin origin, String label, Integer weight, BigDecimal grade,
            LocalDate dueDate, SubmissionStatus submissionStatus) {
    }

    public record SessionView(Instant expiresAt) {
    }

}
