package com.sigea.guardianaccess.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Frozen response contract of {@code GET /api/v1/guardian-access/profile}. The field names are
 * part of the public API and must not change: the frontend renders them as they are.
 */
public record GuardianProfileResponse(StudentView student, EnrollmentView enrollment, MetricsView metrics,
        List<ActivityView> activities, SessionView session) {

    public record StudentView(String firstName, String lastName, String documentType, String documentNumber) {
    }

    public record EnrollmentView(Integer academicYear, String grade, String group, Integer period) {
    }

    public record MetricsView(BigDecimal generalAverage, AverageStatus averageStatus,
            Integer attendancePercentage, AttendanceStatus attendanceStatus) {
    }

    public record ActivityView(String subject, String title, LocalDate dueDate, String status) {
    }

    public record SessionView(Instant expiresAt) {
    }

}
