package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.FindLegislativeBodyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.ListLegislativeEventsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.ListLegislativeBodiesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Órgãos (comissões etc.) e agenda de eventos. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeBodiesService {

    private final ListLegislativeBodiesUsecase list;
    private final FindLegislativeBodyUsecase detalhe;
    private final ListLegislativeEventsUsecase eventos;

    public LegislativeBodiesService(ListLegislativeBodiesUsecase list, FindLegislativeBodyUsecase detalhe, ListLegislativeEventsUsecase eventos) {
        this.list = list;
        this.detalhe = detalhe;
        this.eventos = eventos;
    }

    public Page<LegislativeBodyQueries.Listing> list(LegislativeBodyQueries.Filter filter) {
        return list.execute(filter);
    }

    public LegislativeBodyQueries.Detail detalhe(int id, int ano) {
        return detalhe.execute(new FindLegislativeBodyUsecase.Input(id, ano));
    }

    public Page<LegislativeBodyQueries.LegislativeEvent> eventos(LegislativeBodyQueries.LegislativeEventFilter filter) {
        return eventos.execute(filter);
    }
}
