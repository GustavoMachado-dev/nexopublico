package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatisticsTest {

    @Test
    void medianWithOddAndEvenCount() {
        assertThat(Statistics.median(new long[]{1, 3, 9})).isEqualTo(3);
        assertThat(Statistics.median(new long[]{1, 3, 9, 11})).isEqualTo(6);
    }

    @Test
    void madIgnoresExtreme() {
        long[] values = {10, 11, 12, 13, 1_000};
        long median = Statistics.median(values);
        // deviations: 2, 1, 0, 1, 988 -> sorted 0, 1, 1, 2, 988 -> median 1
        assertThat(Statistics.mad(values, median)).isEqualTo(1);
    }

    @Test
    void nearestRankPercentile() {
        long[] values = {10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        assertThat(Statistics.percentile(values, 90)).isEqualTo(90);
        assertThat(Statistics.percentile(values, 100)).isEqualTo(100);
        assertThat(Statistics.percentile(values, 0)).isEqualTo(10);
        // Fractional p (outlier criterion): rank ceil(0.995 × 10) = 10; ceil(0.155 × 10) = 2.
        assertThat(Statistics.percentile(values, 99.5)).isEqualTo(100);
        assertThat(Statistics.percentile(values, 15.5)).isEqualTo(20);
        assertThatThrownBy(() -> Statistics.percentile(values, 100.1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void withoutValuesFails() {
        assertThatThrownBy(() -> Statistics.median(new long[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
