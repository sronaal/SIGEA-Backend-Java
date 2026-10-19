package com.sigea.studentportal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.sigea.submissions.SubmissionStatus;

/**
 * Answer of {@code GET /api/v1/students/me/submissions} and of
 * {@code POST /api/v1/activities/{id}/submissions}: the deliveries of the student with their
 * derived state. The field names are part of the public API.
 */
public record StudentSubmissionsResponse(List<SubmissionView> submissions) {

    public record SubmissionView(Long id, Long activityId, String title, String subject,
            LocalDateTime submittedAt, SubmissionStatus status, BigDecimal grade, String feedback) {
    }

}
