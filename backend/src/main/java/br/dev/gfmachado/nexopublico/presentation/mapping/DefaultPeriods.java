package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.rule.DefaultPeriod;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Valores padrão de ano e período das consultas, a partir do dado mais recente da base (DefaultPeriod), para que
 * nenhuma página dependa de o visitante escolher um período com dados. As datas vêm da situação dos dados, em
 * cache e limpa ao fim de cada carga.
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

    /** Ano das reuniões de um órgão: o do último evento da base. */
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
