package com.sigea.academic.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.sigea.academic.AverageStatus;
import com.sigea.academic.GradeItem;
import com.sigea.academic.GradeOrigin;

/**
 * The weighted average of the academic grades (specification §8.2 and §10.2), in one place: the
 * rule is the most delicate of the system and every read-model must apply the same one.
 *
 * <p>The average is {@code SUM(nota * ponderacion) / SUM(ponderacion)} over the graded
 * assessments only; the ungraded ones are excluded from the provisional average. A metric that
 * cannot be computed is reported as {@code null} plus {@link AverageStatus#UNAVAILABLE}, never as
 * an invented number.
 */
public final class AcademicAverageCalculator {

    /** The highest grade of the scale. */
    public static final BigDecimal MAX_GRADE = new BigDecimal("5.0");

    private static final BigDecimal FULL_WEIGHT = BigDecimal.valueOf(100);

    private AcademicAverageCalculator() {
    }

    /** A grade with the weight of its assessment. */
    public record WeightedGrade(BigDecimal grade, int weight) {
    }

    /**
     * @param gradedCount the graded assessments
     * @param requiredCount the active assessments
     * @param totalWeight the sum of the weights of the active assessments
     * @return the state of the average
     */
    public static AverageStatus status(int gradedCount, int requiredCount, int totalWeight) {
        if (gradedCount <= 0) {
            return AverageStatus.UNAVAILABLE;
        }
        if (gradedCount == requiredCount && totalWeight == FULL_WEIGHT.intValue()) {
            return AverageStatus.DEFINITIVE;
        }
        return AverageStatus.PROVISIONAL;
    }

    /**
     * @param weightedSum the sum of {@code nota * ponderacion} of the graded assessments
     * @param ponderationSum the sum of the weights of the graded assessments
     * @return the average with one decimal, or {@code null} when there is no graded assessment
     */
    public static BigDecimal weightedAverage(BigDecimal weightedSum, BigDecimal ponderationSum) {
        if (weightedSum == null || ponderationSum == null || ponderationSum.signum() <= 0) {
            return null;
        }
        return weightedSum.divide(ponderationSum, 1, RoundingMode.HALF_UP);
    }

    /**
     * @param grades the graded assessments with their weights
     * @return the average with one decimal, or {@code null} when there is no graded assessment
     */
    public static BigDecimal weightedAverage(List<WeightedGrade> grades) {
        if (grades == null || grades.isEmpty()) {
            return null;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal ponderationSum = BigDecimal.ZERO;
        for (WeightedGrade grade : grades) {
            if (grade.grade() == null) {
                continue;
            }
            weightedSum = weightedSum.add(grade.grade().multiply(BigDecimal.valueOf(grade.weight())));
            ponderationSum = ponderationSum.add(BigDecimal.valueOf(grade.weight()));
        }
        return weightedAverage(weightedSum, ponderationSum);
    }

    /**
     * The outcome of the unified average over assessments and activities.
     *
     * @param weightedSum the numerator {@code SUM(nota * ponderacion)} of the resolved items, or
     *        {@code null} when there was no item to weigh
     * @param average the average with one decimal, or {@code null} when nothing is computable
     * @param status the state of the average
     * @param activeWeight the sum of the weights of the resolved items
     */
    public record AverageResult(BigDecimal weightedSum, BigDecimal average, AverageStatus status, int activeWeight) {
    }

    /**
     * Whether an item already contributes to the average: it has a grade, or it is an overdue
     * activity without a submission (counted as 0). This is the single definition of a resolved
     * item; the average and the gradebook totals both derive from it.
     *
     * @param item the item to resolve
     * @param today the reference date used to decide whether an activity is overdue
     * @return {@code true} when the item already counts towards the average
     */
    public static boolean isResolved(GradeItem item, LocalDate today) {
        Objects.requireNonNull(today, "today");
        if (item.grade() != null) {
            return true;
        }
        return item.origin() == GradeOrigin.ACTIVIDAD
                && item.dueDate() != null
                && item.dueDate().isBefore(today)
                && item.submissionStatus() == null;
    }

    /**
     * The unified weighted average of assessments and activities over one shared 100% budget
     * (specification §1.1 F4). An item is resolved when it has a grade, or when it is an overdue
     * activity without a submission (counted as 0). The pending items are excluded from the
     * provisional average. A real 0 grade is a resolved grade, never "no grade".
     *
     * @param items the assessments and activities to weigh
     * @param today the reference date used to decide whether an activity is overdue
     * @return the weighted sum, the average, its status and the active weight
     */
    public static AverageResult average(List<GradeItem> items, LocalDate today) {
        Objects.requireNonNull(today, "today");
        if (items == null || items.isEmpty()) {
            return new AverageResult(null, null, AverageStatus.UNAVAILABLE, 0);
        }

        BigDecimal weightedSum = BigDecimal.ZERO;
        int activeWeight = 0;
        boolean everyPositiveItemResolved = true;

        for (GradeItem item : items) {
            if (isResolved(item, today)) {
                BigDecimal contribution = item.grade() != null ? item.grade() : BigDecimal.ZERO;
                weightedSum = weightedSum.add(contribution.multiply(BigDecimal.valueOf(item.weight())));
                activeWeight += item.weight();
            } else if (item.weight() > 0) {
                everyPositiveItemResolved = false;
            }
        }

        AverageStatus status;
        if (activeWeight == 0) {
            status = AverageStatus.UNAVAILABLE;
        } else if (everyPositiveItemResolved && activeWeight == FULL_WEIGHT.intValue()) {
            status = AverageStatus.DEFINITIVE;
        } else {
            status = AverageStatus.PROVISIONAL;
        }

        BigDecimal average = activeWeight == 0
                ? null
                : weightedSum.divide(BigDecimal.valueOf(activeWeight), 1, RoundingMode.HALF_UP);
        return new AverageResult(weightedSum, average, status, activeWeight);
    }

}
