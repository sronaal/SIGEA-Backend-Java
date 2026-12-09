package com.sigea.teacherworkspace.dto;

import java.math.BigDecimal;
import java.util.List;

import com.sigea.academic.AverageStatus;
import com.sigea.academic.GradeOrigin;
import com.sigea.activities.ActivityType;
import com.sigea.submissions.SubmissionStatus;

/**
 * Answer of {@code GET /api/v1/assignments/{id}/gradebook}: the unified gradebook of the
 * assignment (specification F4 §1.3). Every active assessment and every weighted activity of the
 * shared 100 % budget is a column, every actively enrolled student is a row, and each cell holds
 * the grade of that student in that column. The row average and the class totals come from the
 * single academic rule of {@code AcademicAverageCalculator}. The field names are part of the
 * public API.
 */
public record GradebookResponse(AssignmentView assignment, GradebookTotals totals,
        List<GradebookColumn> columns, List<GradebookRow> rows) {

    /**
     * The consolidated figures of the whole class: every resolved cell of every row, so the
     * numerator adds up {@code grade * weight} across students and the denominator adds up the
     * weights of those cells.
     *
     * @param weightedSum the sum of {@code grade * weight} over every resolved cell
     * @param weightSum the sum of the weights of the resolved cells
     * @param average the class average with one decimal, or {@code null} without graded cells
     * @param averageStatus {@code DEFINITIVE} only when every cell is resolved and the columns
     *        consume the full 100 % budget
     */
    public record GradebookTotals(BigDecimal weightedSum, int weightSum, BigDecimal average,
            AverageStatus averageStatus) {
    }

    /**
     * A column of the gradebook.
     *
     * @param kind the pedagogical type of an activity column ({@code TAREA}, {@code TALLER}, ...);
     *        {@code null} for a formal assessment, which has no pedagogical type
     */
    public record GradebookColumn(Long id, String label, GradeOrigin origin, int weight, ActivityType kind) {
    }

    /**
     * A student row: its unified average over the cells of the row and the cells themselves.
     */
    public record GradebookRow(Long studentId, String nombres, String apellidos,
            BigDecimal average, AverageStatus averageStatus, List<GradebookCell> cells) {
    }

    /**
     * A cell of the gradebook.
     *
     * @param submissionStatus {@code PENDIENTE} when the student has not delivered the activity
     *        yet, {@code ENTREGADA} when the delivery has no grade and {@code CALIFICADA} when it
     *        has; {@code null} for a formal assessment, which has no delivery at all
     * @param submissionId the delivery behind the cell, or {@code null} when there is none
     */
    public record GradebookCell(BigDecimal grade, SubmissionStatus submissionStatus, Long submissionId) {
    }

}
