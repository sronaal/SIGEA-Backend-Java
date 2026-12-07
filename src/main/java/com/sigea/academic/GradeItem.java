package com.sigea.academic;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A neutral, immutable read model of one weighted item of the academic average. It unifies the
 * assessments ({@code evaluaciones}) and the activities ({@code actividades}) behind a single
 * shape so the calculation rule never depends on the JPA entities of the {@code grades},
 * {@code assessments} or {@code activities} packages.
 *
 * @param id the identifier of the underlying row, may be {@code null} for an unsaved item
 * @param label the human readable name of the item
 * @param origin whether the item is an assessment or an activity
 * @param weight the percentage of the shared 100% budget
 * @param grade the grade already recorded, or {@code null} when the item is not graded yet
 * @param submissionStatus the derived delivery state, or {@code null} when there is no submission
 * @param dueDate the deadline of the item, or {@code null} when the item has no due date
 */
public record GradeItem(
        Long id,
        String label,
        GradeOrigin origin,
        int weight,
        BigDecimal grade,
        String submissionStatus,
        LocalDate dueDate) {
}
