package br.dev.gfmachado.nexopublico.core.rule;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Which data the database must have and does not: the reference data of each legislative term and the annual files
 * of each year since {@link #FIRST_YEAR}. Feeds the automatic repair (presentation/scheduling/DataRepair), which
 * rebuilds a lost or partial database on its own, and the site notice while years are missing.
 *
 * In January the current year is left out (see {@link ChamberCalendar}): the Chamber has barely published it, and the
 * daily data load already takes care of it.
 */
public final class DataCoverage {

    /** First year with allowance data in the Chamber's files; the site's queries start here too. */
    public static final int FIRST_YEAR = 2008;

    /** Missing legislative terms (reference data) and years (annual files), newest first. */
    public record Gap(List<Integer> terms, List<Integer> years) {

        /** True when the database has everything. */
        public boolean isEmpty() {
            return terms.isEmpty() && years.isEmpty();
        }
    }

    /** Static rules only; the class is not instantiated. */
    private DataCoverage() {}

    /** What is missing on {@code today}, given the legislative terms and the years already loaded; newest first. */
    public static Gap missing(LocalDate today, Collection<Integer> loadedTerms, Collection<Integer> loadedYears) {
        /** Every year from the last one down to {@link #FIRST_YEAR}, except those already loaded. */
        List<Integer> years = newestFirst(FIRST_YEAR, ChamberCalendar.lastYear(today))
            .filter(y -> !loadedYears.contains(y))
        .toList();

        /** The legislative terms of those years, down to the one in progress on {@link #FIRST_YEAR}. */
        List<Integer> terms = newestFirst(
            ChamberCalendar.term(LocalDate.of(FIRST_YEAR, 2, 1)),
            ChamberCalendar.term(today)
        )
            .filter(t -> !loadedTerms.contains(t))
        .toList();

        return new Gap(terms, years);
    }

    /** The numbers from {@code last} down to {@code first}. */
    private static Stream<Integer> newestFirst(int first, int last) {
        return IntStream.rangeClosed(first, last)
            .map(n -> last + first - n)
        .boxed();
    }
}
