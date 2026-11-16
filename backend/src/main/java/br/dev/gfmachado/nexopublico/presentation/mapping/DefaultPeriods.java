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

    public DefaultPeriods(ReferencesService references) {
        this.references = references;
    }

    public int expensesYear() {
        return DefaultPeriod.year(dates().expensesYear(), Dates.today());
    }

    public int proceedingsYear() {
        return DefaultPeriod.year(dates().proceedingsYear(), Dates.today());
    }

    /** Year of a legislative body's meetings: that of the latest event in the database. */
    public int eventsYear() {
        LocalDate lastItem = dates().lastEvent();
        return DefaultPeriod.year(lastItem == null ? null : lastItem.getYear(), Dates.today());
    }

    public LocalDate votingEnd() {
        return DefaultPeriod.end(dates().lastVotingEvent(), Dates.today());
    }

    public LocalDate agendaStart() {
        return DefaultPeriod.agendaStart(dates().lastEvent(), Dates.today());
    }

    private ReferenceQueries.DatabaseDates dates() {
        return references.dataStatus().dates();
    }
}
