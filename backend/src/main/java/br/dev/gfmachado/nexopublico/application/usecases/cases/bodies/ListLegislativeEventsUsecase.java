package br.dev.gfmachado.nexopublico.application.usecases.cases.bodies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Agenda: meetings, sessions and hearings in the period. */
@Component
public class ListLegislativeEventsUsecase implements Usecase<LegislativeBodyQueries.LegislativeEventFilter, Page<LegislativeBodyQueries.LegislativeEvent>> {

    private final LegislativeBodyQueryPort port;

    public ListLegislativeEventsUsecase(LegislativeBodyQueryPort port) {
        this.port = port;
    }

    @Override
    public Page<LegislativeBodyQueries.LegislativeEvent> execute(LegislativeBodyQueries.LegislativeEventFilter entry) {
        return port.events(entry);
    }
}
