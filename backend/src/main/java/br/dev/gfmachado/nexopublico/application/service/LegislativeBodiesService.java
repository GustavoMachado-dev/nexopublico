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

    /** Receives the list and detail use cases of the bodies and the event agenda. */
    public LegislativeBodiesService(
        ListLegislativeBodiesUsecase list,
        FindLegislativeBodyUsecase detail,
        ListLegislativeEventsUsecase events
    ) {
        this.list = list;
        this.detail = detail;
        this.events = events;
    }

    /** One page of legislative bodies matching the filter. */
    public Page<LegislativeBodyQueries.Listing> list(LegislativeBodyQueries.Filter filter) {
        return list.execute(filter);
    }

    /** Detail of a legislative body in the year. */
    public LegislativeBodyQueries.Detail detail(int id, int year) {
        return detail.execute(new FindLegislativeBodyUsecase.Input(id, year));
    }

    /** One page of the event agenda matching the filter. */
    public Page<LegislativeBodyQueries.LegislativeEvent> events(LegislativeBodyQueries.LegislativeEventFilter filter) {
        return events.execute(filter);
    }
}
