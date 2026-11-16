package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Hourly rate-limit totals: they are only emitted in the following hour and carry no IPs. */
class HourlySummaryTest {

    private static final long HOUR = 3_600_000L;
    private static final long T0 = 1_000 * HOUR;

    private final List<HourlySummary.Summary> output = new ArrayList<>();
    private final HourlySummary summary = new HourlySummary(output::add);

    @Test
    void hourSummaryIsEmittedOnFirstRequestOfNextHour() {
        summary.register(T0, "203.0.113.1", true, false);
        summary.register(T0 + 10, "203.0.113.1", true, true);
        summary.register(T0 + 20, "203.0.113.2", false, false);
        summary.register(T0 + HOUR - 1, "203.0.113.3", false, true);
        assertThat(output).isEmpty();

        summary.register(T0 + HOUR, "203.0.113.1", true, false);
        assertThat(output).containsExactly(
                new HourlySummary.Summary(Instant.ofEpochMilli(T0), 2, 2, 3, false, 1, 1, 2));
    }

    @Test
    void nextHourStartsFromZero() {
        summary.register(T0, "203.0.113.1", true, true);
        summary.register(T0 + HOUR, "203.0.113.9", false, false);
        summary.register(T0 + 3 * HOUR, "203.0.113.9", false, false);
        assertThat(output).hasSize(2);
        assertThat(output.get(1)).isEqualTo(
                new HourlySummary.Summary(Instant.ofEpochMilli(T0 + HOUR), 0, 1, 1, false, 0, 0, 0));
    }
}
