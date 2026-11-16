package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 21);

    @Test
    void yearIsLatestWithDataNotBeyondCurrent() {
        assertThat(DefaultPeriod.year(2025, TODAY)).isEqualTo(2025);
        assertThat(DefaultPeriod.year(2026, TODAY)).isEqualTo(2026);
        assertThat(DefaultPeriod.year(2027, TODAY)).isEqualTo(2026);
        assertThat(DefaultPeriod.year(null, TODAY)).isEqualTo(2026);
    }

    @Test
    void endIsLatestDateWithData() {
        assertThat(DefaultPeriod.end(LocalDate.of(2025, 12, 23), TODAY)).isEqualTo(LocalDate.of(2025, 12, 23));
        assertThat(DefaultPeriod.end(LocalDate.of(2026, 11, 1), TODAY)).isEqualTo(TODAY);
        assertThat(DefaultPeriod.end(null, TODAY)).isEqualTo(TODAY);
    }

    @Test
    void agendaWithFutureEventsStartsTodayElseInLastEventWeek() {
        assertThat(DefaultPeriod.agendaStart(LocalDate.of(2026, 10, 30), TODAY)).isEqualTo(TODAY);
        assertThat(DefaultPeriod.agendaStart(TODAY, TODAY)).isEqualTo(TODAY);
        // 2025-12-22 is a Monday; 2025-12-24, a Wednesday.
        assertThat(DefaultPeriod.agendaStart(LocalDate.of(2025, 12, 24), TODAY)).isEqualTo(LocalDate.of(2025, 12, 22));
        assertThat(DefaultPeriod.agendaStart(null, TODAY)).isEqualTo(TODAY);
    }
}
