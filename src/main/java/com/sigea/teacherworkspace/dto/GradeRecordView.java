package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;

/**
 * A student of the group with the grade in an assessment. A student without a grade travels with
 * a {@code null} grade, never with an invented default. The field names are part of the public
 * API.
 */
public record GradeRecordView(Long studentId, String studentName, BigDecimal grade) {
}
