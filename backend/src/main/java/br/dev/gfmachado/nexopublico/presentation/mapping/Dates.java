package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.core.rule.ChamberCalendar;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** "Today" and "current year" in the Chamber's time zone (core/rule/ChamberCalendar), for the filter defaults. */
public final class Dates {

    /** Time zone of the Chamber (Brasília), used for every date default. */
    public static final ZoneId BRASILIA = ChamberCalendar.BRASILIA;

    /** Static helpers only; the class is not instantiated. */
    private Dates() {}

    /** Current date in the Brasília time zone. */
    public static LocalDate today() {
        return ChamberCalendar.today(Clock.systemUTC());
    }

    /** Year of the current date in the Brasília time zone. */
    public static int currentYear() {
        return today().getYear();
    }
}
