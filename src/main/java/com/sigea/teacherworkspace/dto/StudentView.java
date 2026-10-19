package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;

import com.sigea.academic.AverageStatus;

/**
 * A student of the group of an assignment, with the average and the attendance of that
 * assignment. A metric that cannot be computed travels as {@code null} plus its status, never as
 * an invented number.
 */
public record StudentView(Long id, String nombres, String apellidos, String tipoDocumento, String numeroDocumento,
        BigDecimal average, AverageStatus averageStatus, Integer attendancePercentage) {
}
