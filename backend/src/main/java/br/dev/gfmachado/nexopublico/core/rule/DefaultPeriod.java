package br.dev.gfmachado.nexopublico.core.rule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Periods used when the query does not specify one. The reference is the most recent data in the database, never
 * a date without data: if the last data load ended before today (Chamber in recess, delayed load, stale local
 * database), the page shows the last period with data instead of an empty list.
 */
public final class DefaultPeriod {

    /** Window for voting event listings without a period; with a text or proposal search, {@link #SEARCH_DAYS}. */
    public static final int VOTING_DAYS = 90;
    /** A search without a period covers the largest accepted range (1 year). */
    public static final int SEARCH_DAYS = 364;
    public static final int AGENDA_DAYS = 7;

    private DefaultPeriod() {}

    /** Default year: the most recent one with data, not past the current year; with no data, the current year. */
    public static int year(Integer latest, LocalDate today) {
        return latest == null ? today.getYear() : Math.min(latest, today.getYear());
    }

    /** Default end of a period: the most recent date with data, not past today. */
    public static LocalDate end(LocalDate latest, LocalDate today) {
        return latest == null || latest.isAfter(today) ? today : latest;
    }

    /**
     * Default agenda start: today, if there are events from today onwards; otherwise, the Monday of the week of the
     * last event in the database.
     */
    public static LocalDate agendaStart(LocalDate lastEvent, LocalDate today) {
        if (lastEvent == null || !lastEvent.isBefore(today)) return today;
        return lastEvent.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
