package br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Agenda: reuniões, sessões e audiências no período. */
@Component
public class ListLegislativeEventsUsecase implements Usecase<LegislativeBodyQueries.LegislativeEventFilter, Page<LegislativeBodyQueries.LegislativeEvent>> {

    private final LegislativeBodyQueryPort porta;

    public ListLegislativeEventsUsecase(LegislativeBodyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<LegislativeBodyQueries.LegislativeEvent> executar(LegislativeBodyQueries.LegislativeEventFilter entrada) {
        return porta.eventos(entrada);
    }
}
