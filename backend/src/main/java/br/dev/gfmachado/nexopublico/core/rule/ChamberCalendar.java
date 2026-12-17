package br.dev.gfmachado.nexopublico.core.rule;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The Chamber's calendar, the single source for the date rules of the data loads, the data repair and the site:
 * the Brasília time zone, today's date there, the legislative term in progress and which years still receive data.
 *
 * January belongs to the previous year: the Chamber keeps adding December entries to the previous year's files
 * during January and has barely published the new year.
 */
public final class ChamberCalendar {

    /** Time zone of the Chamber, as text for annotations such as {@code @Scheduled(zone = ...)}. */
    public static final String ZONE = "America/Sao_Paulo";

    /** Time zone of the Chamber (Brasília), for every "today" of the application. */
    public static final ZoneId BRASILIA = ZoneId.of(ZONE);

    /** Static rules only; the class is not instantiated. */
    private ChamberCalendar() {}

    /** Current date in Brasília, whatever the clock's own zone. */
    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), BRASILIA);
    }

    /**
     * Legislative term in progress on the date. Terms start on February 1st, every four years (the 57th in 2023);
     * the formula holds since the 48th term (1987).
     */
    public static int term(LocalDate date) {
        return (date.minusMonths(1).getYear() - 1795) / 4;
    }

    /** Last year the database must have on {@code today}: the current one, or the previous one in January. */
    public static int lastYear(LocalDate today) {
        return today.minusMonths(1).getYear();
    }

    /**
     * Years whose files the Chamber still regenerates on {@code today}, oldest first: the current one and, in
     * January, also the previous one.
     */
    public static List<Integer> yearsToRefresh(LocalDate today) {
        return IntStream.rangeClosed(lastYear(today), today.getYear())
            .boxed()
        .toList();
    }
}
