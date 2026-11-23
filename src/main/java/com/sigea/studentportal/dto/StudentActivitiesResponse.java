package com.sigea.studentportal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.sigea.submissions.SubmissionStatus;

/**
 * Answer of {@code GET /api/v1/students/me/activities}: only the published activities of the
 * groups of the student, with the state derived from its delivery. The field names are part of the
 * public API.
 */
public record StudentActivitiesResponse(List<ActivityView> activities) {

    public record ActivityView(Long id, String title, String subject, LocalDate dueDate, String description,
            SubmissionStatus status, BigDecimal grade, String feedback, Long submissionId) {
    }

}
