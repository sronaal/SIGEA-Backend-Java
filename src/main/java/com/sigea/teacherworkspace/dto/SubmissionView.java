package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.sigea.files.dto.FileMetadata;
import com.sigea.submissions.SubmissionStatus;

/**
 * A delivery of an activity as the professor sees it: the student, the moment of the delivery, the
 * content, the derived state, the grade with its feedback, its attachments and the audit of the
 * grading. A student enrolled without a delivery appears with {@code id = null} and state
 * {@code PENDIENTE}. The field names are part of the public API.
 */
public record SubmissionView(Long id, Long studentId, String studentName, LocalDateTime submittedAt,
        String content, SubmissionStatus status, BigDecimal grade, String feedback,
        List<FileMetadata> files, LocalDateTime gradedAt, Long gradedBy, String gradedByName) {
}
