package com.sigea.academic.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sigea.academic.AverageStatus;

/**
 * The weighted average rule of specification §8.2 and §10.2: the ungraded assessments are
 * excluded from the provisional average, the average is definitive only when every required
 * assessment is graded and the active weights add up to 100%, and a metric that cannot be
 * computed is never reported as a number.
 */
class AcademicAverageCalculatorTest {

    private static final BigDecimal FULL_WEIGHT = BigDecimal.valueOf(100);

    @Test
    void theWeightedAverageUsesTheWeights() {
        List<AcademicAverageCalculator.WeightedGrade> grades = List.of(
                new AcademicAverageCalculator.WeightedGrade(new BigDecimal("4.5"), 40),
                new AcademicAverageCalculator.WeightedGrade(new BigDecimal("4.0"), 60));

        assertThat(AcademicAverageCalculator.weightedAverage(grades)).isEqualByComparingTo("4.2");
    }

    @Test
    void theWeightedAverageExcludesTheUngradedAssessments() {
        BigDecimal weightedSum = new BigDecimal("4.5").multiply(BigDecimal.valueOf(40));
        BigDecimal ponderationSum = BigDecimal.valueOf(40);

        assertThat(AcademicAverageCalculator.weightedAverage(weightedSum, ponderationSum))
                .isEqualByComparingTo("4.5");
    }

    @Test
    void theWeightedAverageIgnoresTheNullGradesOfTheList() {
        List<AcademicAverageCalculator.WeightedGrade> grades = List.of(
                new AcademicAverageCalculator.WeightedGrade(new BigDecimal("4.0"), 40),
                new AcademicAverageCalculator.WeightedGrade(null, 60));

        assertThat(AcademicAverageCalculator.weightedAverage(grades)).isEqualByComparingTo("4.0");
    }

    @Test
    void anAverageWithoutGradesIsNull() {
        assertThat(AcademicAverageCalculator.weightedAverage(BigDecimal.ZERO, BigDecimal.ZERO)).isNull();
        assertThat(AcademicAverageCalculator.weightedAverage(null, null)).isNull();
        assertThat(AcademicAverageCalculator.weightedAverage(List.of())).isNull();
    }

    @Test
    void theAverageHasOneDecimal() {
        BigDecimal weightedSum = new BigDecimal("10.0").multiply(BigDecimal.valueOf(30));
        BigDecimal ponderationSum = BigDecimal.valueOf(30);

        assertThat(AcademicAverageCalculator.weightedAverage(weightedSum, ponderationSum).scale())
                .isEqualTo(1);
    }

    @Test
    void withoutDataTheStatusIsUnavailable() {
        assertThat(AcademicAverageCalculator.status(0, 3, 100)).isEqualTo(AverageStatus.UNAVAILABLE);
        assertThat(AcademicAverageCalculator.status(0, 0, 0)).isEqualTo(AverageStatus.UNAVAILABLE);
    }

    @Test
    void aPartialAverageIsProvisional() {
        assertThat(AcademicAverageCalculator.status(1, 3, 100)).isEqualTo(AverageStatus.PROVISIONAL);
    }

    @Test
    void aCompleteAverageWithoutTheWholeWeightIsProvisional() {
        assertThat(AcademicAverageCalculator.status(2, 2, 70)).isEqualTo(AverageStatus.PROVISIONAL);
    }

    @Test
    void aCompleteAverageWithTheWholeWeightIsDefinitive() {
        assertThat(AcademicAverageCalculator.status(2, 2, 100)).isEqualTo(AverageStatus.DEFINITIVE);
        assertThat(AcademicAverageCalculator.status(2, 2, FULL_WEIGHT.intValue()))
                .isEqualTo(AverageStatus.DEFINITIVE);
    }

}
