package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Origin of visits and file accesses in the last {@value #DAYS} days, including today. An
 * origin with fewer than {@value #MIN_PER_ORIGIN} visits in the period is not published by name
 * (it goes to "outras"): this avoids exposing internal or low-traffic domains, such as a
 * company's intranet.
 */
@Component
public class QueryOriginsUsecase implements Usecase<LocalDate, OriginsAndAccesses> {

    /** Days of the period, including today. */
    static final int DAYS = 30;

    /** Minimum visits in the period for an origin to be published by name. */
    static final int MIN_PER_ORIGIN = 5;

    private final VisitPort visits;
    private final FileAccessPort accesses;

    /** Receives the visit and file access stores. */
    public QueryOriginsUsecase(VisitPort visits, FileAccessPort accesses) {
        this.visits = visits;
        this.accesses = accesses;
    }

    /** Reads the origins and the file accesses of the period that ends today. */
    @Override
    public OriginsAndAccesses execute(LocalDate today) {
        LocalDate start = today.minusDays(DAYS - 1);

        return new OriginsAndAccesses(
            start,
            today,
            MIN_PER_ORIGIN,
            visits.origins(start, today, MIN_PER_ORIGIN),
            accesses.accesses(start, today)
        );
    }
}
