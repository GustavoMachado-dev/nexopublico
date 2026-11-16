package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SpendingAssessmentTest {

    @Test
    void calculateIgnoresRefundsAndZeros() {
        CategoryStatistics e = SpendingAssessment.calculate(7, new long[]{-500, 0, 100, 200, 300});
        assertThat(e.entries()).isEqualTo(3);
        assertThat(e.median()).isEqualTo(200);
        assertThat(e.mad()).isEqualTo(100);
        assertThat(e.p90()).isEqualTo(300);
    }

    @Test
    void robustZScore() {
        // median 10,000, MAD 1,000: threshold = 10,000 + 3.5 × 1,000 / 0.6745 ≈ 15,189
        CategoryStatistics e = new CategoryStatistics(1, 100, 10_000, 1_000, 12_000);
        assertThat(SpendingAssessment.aboveNormal(15_100, e)).isFalse();
        assertThat(SpendingAssessment.aboveNormal(15_300, e)).isTrue();
    }

    @Test
    void zeroMadUsesP90() {
        CategoryStatistics e = new CategoryStatistics(1, 100, 5_000, 0, 5_000);
        assertThat(SpendingAssessment.aboveNormal(5_000, e)).isFalse();
        assertThat(SpendingAssessment.aboveNormal(5_001, e)).isTrue();
    }

    @Test
    void refundAndNoStatisticAreNeverAboveNormal() {
        CategoryStatistics e = new CategoryStatistics(1, 100, 10_000, 1_000, 12_000);
        assertThat(SpendingAssessment.aboveNormal(-1_000_000, e)).isFalse();
        assertThat(SpendingAssessment.aboveNormal(1_000_000, null)).isFalse();
        assertThat(SpendingAssessment.aboveNormal(1_000_000, new CategoryStatistics(1, 0, 0, 0, 0))).isFalse();
    }
}
