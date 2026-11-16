package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Visits and page views for today, the current week, month and year, and the total. */
@Component
public class QueryVisitsUsecase implements Usecase<LocalDate, Visits> {

    private final VisitPort visits;

    public QueryVisitsUsecase(VisitPort visits) {
        this.visits = visits;
    }

    @Override
    public Visits execute(LocalDate today) {
        return visits.counts(today);
    }
}
