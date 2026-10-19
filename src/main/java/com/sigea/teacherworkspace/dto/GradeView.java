package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;

/**
 * A persisted grade: the student and its grade in the assessment. The field names are part of the
 * public API.
 */
public record GradeView(Long id, Long studentId, BigDecimal grade) {
}
