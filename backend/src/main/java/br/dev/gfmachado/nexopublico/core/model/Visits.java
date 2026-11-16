package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Visit counts per calendar period (Brasília time).
 *
 * Visit: one distinct browser on one day. For a period longer than a day, {@code visits} is the sum of the daily
 * visits: the same person on two days counts twice (the method does not recognize browsers across days).
 *
 * @param since First day with a count; null if there has been no visit yet.
 */
public record Visits(DatePeriod today, DatePeriod week, DatePeriod month, DatePeriod year, DatePeriod total, LocalDate since) {

    /** @param start First day of the period (the week starts on Monday). */
    public record DatePeriod(LocalDate start, long visits, long pages) {}
}
