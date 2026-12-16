package br.dev.gfmachado.nexopublico.presentation.mapping;

import java.time.LocalDate;
import java.time.ZoneId;

/** "Today" and "current year" in the Chamber's time zone, for the filter defaults. */
public final class Dates {

    /** Time zone of the Chamber (Brasília), used for every date default. */
    public static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    /** Static helpers only; the class is not instantiated. */
    private Dates() {}

    /** Current date in the Brasília time zone. */
    public static LocalDate today() {
        return LocalDate.now(BRASILIA);
    }

    /** Year of the current date in the Brasília time zone. */
    public static int currentYear() {
        return today().getYear();
    }
}
