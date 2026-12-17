package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** The Chamber's calendar: Brasília's date, the legislative term in progress and the years still receiving data. */
class ChamberCalendarTest {

    @Test
    void todayIsTheDateInBrasiliaWhateverTheClockZone() {
        Clock utc = Clock.fixed(Instant.parse("2027-01-01T02:00:00Z"), ZoneOffset.UTC);

        assertThat(ChamberCalendar.today(utc)).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void termChangesOnFebruaryFirst() {
        assertThat(ChamberCalendar.term(LocalDate.of(2023, 1, 31))).isEqualTo(56);
        assertThat(ChamberCalendar.term(LocalDate.of(2023, 2, 1))).isEqualTo(57);
        assertThat(ChamberCalendar.term(LocalDate.of(2008, 6, 1))).isEqualTo(53);
        assertThat(ChamberCalendar.term(LocalDate.of(2027, 1, 15))).isEqualTo(57);
        assertThat(ChamberCalendar.term(LocalDate.of(2027, 2, 1))).isEqualTo(58);
    }

    @Test
    void januaryBelongsToThePreviousYear() {
        assertThat(ChamberCalendar.lastYear(LocalDate.of(2027, 1, 31))).isEqualTo(2026);
        assertThat(ChamberCalendar.lastYear(LocalDate.of(2027, 2, 1))).isEqualTo(2027);
        assertThat(ChamberCalendar.lastYear(LocalDate.of(2026, 12, 31))).isEqualTo(2026);
    }

    @Test
    void januaryRefreshesThePreviousYearToo() {
        assertThat(ChamberCalendar.yearsToRefresh(LocalDate.of(2027, 1, 10))).containsExactly(2026, 2027);
        assertThat(ChamberCalendar.yearsToRefresh(LocalDate.of(2027, 2, 1))).containsExactly(2027);
        assertThat(ChamberCalendar.yearsToRefresh(LocalDate.of(2026, 12, 17))).containsExactly(2026);
    }
}
