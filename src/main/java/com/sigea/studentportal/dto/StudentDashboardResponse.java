package com.sigea.studentportal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.sigea.academic.AverageStatus;
import com.sigea.submissions.SubmissionStatus;

/**
 * Answer of {@code GET /api/v1/students/me/dashboard}: the real metrics of the student and the
 * next activities with the latest grades. A metric without data is {@code null} plus its
 * {@code UNAVAILABLE} state, never an invented number. The field names are part of the public API.
 */
public record StudentDashboardResponse(MetricsView metrics, List<NextActivityView> nextActivities,
        List<RecentGradeView> recentGrades) {

    public record MetricsView(BigDecimal generalAverage, AverageStatus averageStatus,
            Integer attendancePercentage, AttendanceAvailability attendanceStatus, int pendingActivities,
            int submittedActivities, int gradedActivities) {
    }

    public record NextActivityView(Long id, String title, String subject, LocalDate dueDate,
            SubmissionStatus status) {
    }

    public record RecentGradeView(String assessment, String subject, int weight, BigDecimal grade) {
    }

}
