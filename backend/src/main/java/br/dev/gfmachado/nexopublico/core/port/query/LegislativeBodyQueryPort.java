package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;

import java.util.Optional;

public interface LegislativeBodyQueryPort {

    Page<LegislativeBodyQueries.Listing> list(LegislativeBodyQueries.Filter filter);

    /** Legislative body with current details, members and pending items; meetings/attendance only in {@code year}. */
    Optional<LegislativeBodyQueries.Detail> detail(int id, int year);

    Page<LegislativeBodyQueries.LegislativeEvent> events(LegislativeBodyQueries.LegislativeEventFilter filter);
}
