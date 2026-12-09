package com.sigea.academic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sigea.academic.AverageStatus;
import com.sigea.academic.GradeItem;
import com.sigea.academic.GradeOrigin;

/**
 * The unified weighted-average rule (§1.1 F4): a single 100% budget shared by assessments
 * ({@link GradeOrigin#EVALUACION}) and activities ({@link GradeOrigin#ACTIVIDAD}).
 *
 * <p>An item is resolved when it carries a grade, or when it is an overdue activity without a
 * submission (counted as 0). Everything else is pending and excluded from the provisional
 * average. The average is definitive only when every positive-weight item is resolved and the
 * active weights add up to 100%. A real 0 grade is a resolved grade, never "no grade".</p>
 */
class AcademicAverageCalculatorUnifiedTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final LocalDate PAST = TODAY.minusDays(3);
    private static final LocalDate FUTURE = TODAY.plusDays(3);

    private static GradeItem evaluation(long id, int weight, String grade) {
        return new GradeItem(id, "Evaluation " + id, GradeOrigin.EVALUACION, weight,
                grade == null ? null : new BigDecimal(grade), null, null);
    }

    private static GradeItem activity(long id, int weight, String grade, String submissionStatus,
            LocalDate dueDate) {
        return new GradeItem(id, "Activity " + id, GradeOrigin.ACTIVIDAD, weight,
                grade == null ? null : new BigDecimal(grade), submissionStatus, dueDate);
    }

    private static void assertAverage(String expected, AcademicAverageCalculator.AverageResult result) {
        assertEquals(0, new BigDecimal(expected).compareTo(result.average()),
                () -> "expected average " + expected + " but was " + result.average());
    }

    // 1. Only assessments — reproduces the current behavior (regression).
    @Test
    void onlyAssessmentsReproducesTheExistingBehavior() {
        List<GradeItem> items = List.of(
                evaluation(1, 40, "4.5"),
                evaluation(2, 60, "4.0"));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("4.2", result);
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 2. Assessments + activities share the same budget.
    @Test
    void assessmentsAndActivitiesShareTheSameBudget() {
        List<GradeItem> items = List.of(
                evaluation(1, 50, "4.0"),
                activity(2, 50, "3.0", "CALIFICADA", PAST));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("3.5", result);
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 3. Overdue activity without a submission counts as 0.
    @Test
    void anOverdueActivityWithoutSubmissionCountsAsZero() {
        List<GradeItem> items = List.of(
                evaluation(1, 50, "4.0"),
                activity(2, 50, null, null, PAST));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("2.0", result);
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 4. A not-due activity without a submission is excluded.
    @Test
    void aNotDueActivityWithoutSubmissionIsExcluded() {
        List<GradeItem> items = List.of(
                evaluation(1, 50, "4.0"),
                activity(2, 50, null, null, FUTURE));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("4.0", result);
        assertEquals(50, result.activeWeight());
        assertSame(AverageStatus.PROVISIONAL, result.status());
    }

    // 5. An overdue activity WITH a submission but no grade is excluded (awaiting grade).
    @Test
    void anOverdueSubmittedActivityWithoutGradeIsExcluded() {
        List<GradeItem> items = List.of(
                evaluation(1, 50, "4.0"),
                activity(2, 50, null, "ENTREGADA", PAST));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("4.0", result);
        assertEquals(50, result.activeWeight());
        assertSame(AverageStatus.PROVISIONAL, result.status());
    }

    // 6. Everything resolved but the active weight is below 100% → PROVISIONAL.
    @Test
    void resolvedItemsBelowTheFullWeightAreProvisional() {
        List<GradeItem> items = List.of(
                evaluation(1, 40, "4.0"),
                activity(2, 30, "3.0", "CALIFICADA", PAST));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("3.6", result);
        assertEquals(70, result.activeWeight());
        assertSame(AverageStatus.PROVISIONAL, result.status());
    }

    // 7. Everything resolved and the active weight is exactly 100% → DEFINITIVE.
    @Test
    void resolvedItemsAtTheFullWeightAreDefinitive() {
        List<GradeItem> items = List.of(
                evaluation(1, 60, "4.5"),
                evaluation(2, 20, "3.0"),
                activity(3, 20, "5.0", "CALIFICADA", PAST));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("4.3", result);
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 8. A real 0 grade counts as resolved, never as "no grade".
    @Test
    void aRealZeroGradeIsCounted() {
        List<GradeItem> items = List.of(
                evaluation(1, 60, "0.0"),
                evaluation(2, 40, "4.0"));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("1.6", result);
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 9. The average is rounded HALF_UP to one decimal (3.95 → 4.0).
    @Test
    void theAverageIsRoundedHalfUpToOneDecimal() {
        List<GradeItem> items = List.of(
                evaluation(1, 50, "3.5"),
                evaluation(2, 50, "4.4"));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertAverage("4.0", result);
        assertEquals(1, result.average().scale());
        assertEquals(100, result.activeWeight());
        assertSame(AverageStatus.DEFINITIVE, result.status());
    }

    // 10. No resolved items → null average + UNAVAILABLE.
    @Test
    void withoutResolvedItemsTheAverageIsNullAndUnavailable() {
        List<GradeItem> items = List.of(
                evaluation(1, 60, null),
                activity(2, 40, null, null, FUTURE));

        AcademicAverageCalculator.AverageResult result = AcademicAverageCalculator.average(items, TODAY);

        assertNull(result.average());
        assertEquals(0, result.activeWeight());
        assertSame(AverageStatus.UNAVAILABLE, result.status());
    }

}
