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
        // desvios: 2, 1, 0, 1, 988 -> ordenados 0, 1, 1, 2, 988 -> mediana 1
        assertThat(Statistics.mad(values, median)).isEqualTo(1);
    }

    @Test
    void nearestRankPercentile() {
        long[] values = {10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        assertThat(Statistics.percentile(values, 90)).isEqualTo(90);
        assertThat(Statistics.percentile(values, 100)).isEqualTo(100);
        assertThat(Statistics.percentile(values, 0)).isEqualTo(10);
    }

    @Test
    void withoutValuesFails() {
        assertThatThrownBy(() -> Statistics.median(new long[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
