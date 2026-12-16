package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.rule.DefaultPeriod;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Default year and period values for queries, based on the most recent data in the database (DefaultPeriod), so
 * that no page depends on the visitor choosing a period with data. The dates come from the data status, which is
 * cached and cleared at the end of each data load.
 */
@Component
public class DefaultPeriods {

    private final ReferencesService references;

    /** Receives the reference service that supplies the data status dates. */
    public DefaultPeriods(ReferencesService references) {
        this.references = references;
    }

    /** Spending year: the latest year with expenses in the database, not past the current year. */
    public int expensesYear() {
        return DefaultPeriod.year(
            dates().expensesYear(),
            Dates.today()
        );
    }

    /** Proceedings year: the latest year with proceedings in the database, not past the current year. */
    public int proceedingsYear() {
        return DefaultPeriod.year(
            dates().proceedingsYear(),
            Dates.today()
        );
    }

    /** Year of a legislative body's meetings: that of the latest event in the database. */
    public int eventsYear() {
        LocalDate lastItem = dates().lastEvent();
        /** Without any event, DefaultPeriod falls back to the current year. */
        return DefaultPeriod.year(
            lastItem == null ? null : lastItem.getYear(),
            Dates.today()
        );
    }

    /** End of the voting event window: the latest voting event in the database, not past today. */
    public LocalDate votingEnd() {
        return DefaultPeriod.end(
            dates().lastVotingEvent(),
            Dates.today()
        );
    }

    /** Agenda start: today when there are events from today onwards, otherwise the Monday of the last event's week. */
    public LocalDate agendaStart() {
        return DefaultPeriod.agendaStart(
            dates().lastEvent(),
            Dates.today()
        );
    }

    /** Latest data dates from the cached data status. */
    private ReferenceQueries.DatabaseDates dates() {
        return references.dataStatus().dates();
    }
}
