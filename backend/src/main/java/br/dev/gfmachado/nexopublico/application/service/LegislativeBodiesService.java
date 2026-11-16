package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.FindLegislativeBodyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.ListLegislativeEventsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.bodies.ListLegislativeBodiesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Legislative bodies (committees etc.) and event agenda. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeBodiesService {

    private final ListLegislativeBodiesUsecase list;
    private final FindLegislativeBodyUsecase detail;
    private final ListLegislativeEventsUsecase events;

    public LegislativeBodiesService(ListLegislativeBodiesUsecase list, FindLegislativeBodyUsecase detail, ListLegislativeEventsUsecase events) {
        this.list = list;
        this.detail = detail;
        this.events = events;
    }

    public Page<LegislativeBodyQueries.Listing> list(LegislativeBodyQueries.Filter filter) {
        return list.execute(filter);
    }

    public LegislativeBodyQueries.Detail detail(int id, int year) {
        return detail.execute(new FindLegislativeBodyUsecase.Input(id, year));
    }

    public Page<LegislativeBodyQueries.LegislativeEvent> events(LegislativeBodyQueries.LegislativeEventFilter filter) {
        return events.execute(filter);
    }
}
