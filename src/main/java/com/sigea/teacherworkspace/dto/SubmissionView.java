package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.sigea.submissions.SubmissionStatus;

/**
 * A delivery of an activity as the professor sees it: the student, the moment of the delivery, the
 * content, the derived state and the grade with its feedback. The field names are part of the
 * public API.
 */
public record SubmissionView(Long id, Long studentId, String studentName, LocalDateTime submittedAt,
        String content, SubmissionStatus status, BigDecimal grade, String feedback) {
}
