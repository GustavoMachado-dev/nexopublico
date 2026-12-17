package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class DataCoverageTest {

    private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 16);

    @Test
    void termChangesOnFebruaryFirst() {
        assertThat(DataCoverage.term(LocalDate.of(2023, 1, 31))).isEqualTo(56);
        assertThat(DataCoverage.term(LocalDate.of(2023, 2, 1))).isEqualTo(57);
        assertThat(DataCoverage.term(LocalDate.of(2008, 6, 1))).isEqualTo(53);
        assertThat(DataCoverage.term(LocalDate.of(2027, 1, 15))).isEqualTo(57);
        assertThat(DataCoverage.term(LocalDate.of(2027, 2, 1))).isEqualTo(58);
    }

    @Test
    void emptyDatabaseMissesEverythingNewestFirst() {
        DataCoverage.Gap gap = DataCoverage.missing(DECEMBER, List.of(), List.of());

        assertThat(gap.terms()).containsExactly(57, 56, 55, 54, 53);
        assertThat(gap.years()).hasSize(19);
        assertThat(gap.years().getFirst()).isEqualTo(2026);
        assertThat(gap.years().getLast()).isEqualTo(DataCoverage.FIRST_YEAR);
        assertThat(gap.isEmpty()).isFalse();
    }

    @Test
    void completeDatabaseMissesNothing() {
        List<Integer> years = IntStream.rangeClosed(2008, 2026)
            .boxed()
        .toList();

        DataCoverage.Gap gap = DataCoverage.missing(DECEMBER, List.of(53, 54, 55, 56, 57), years);

        assertThat(gap.isEmpty()).isTrue();
    }

    @Test
    void partialDatabaseMissesOnlyTheHoles() {
        DataCoverage.Gap gap = DataCoverage.missing(
            DECEMBER,
            List.of(57, 56, 55),
            List.of(2026, 2025, 2024, 2022, 2015, 2014, 2013, 2012, 2011, 2010, 2009, 2008, 2016, 2017, 2018, 2019, 2020)
        );

        assertThat(gap.terms()).containsExactly(54, 53);
        assertThat(gap.years()).containsExactly(2023, 2021);
    }

    @Test
    void januaryLeavesTheNewYearToTheDailyLoad() {
        LocalDate january = LocalDate.of(2027, 1, 10);
        List<Integer> years = IntStream.rangeClosed(2008, 2026)
            .boxed()
        .toList();

        DataCoverage.Gap gap = DataCoverage.missing(january, List.of(53, 54, 55, 56, 57), years);

        assertThat(DataCoverage.lastYear(january)).isEqualTo(2026);
        assertThat(gap.isEmpty()).isTrue();
        assertThat(DataCoverage.missing(LocalDate.of(2027, 2, 1), List.of(53, 54, 55, 56, 57), years).years())
            .containsExactly(2027);
    }
}
