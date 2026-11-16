package br.dev.gfmachado.nexopublico.application.usecases.cases.spending;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Allowance (CEAP) spending overview: totals, monthly series, categories, top deputies and parties. */
@Component
public class FindSpendingOverviewUsecase implements Usecase<SpendingQueries.Filter, SpendingQueries.Overview> {

    static final int RANKING_LIMIT = 20;

    private final SpendingQueryPort port;

    public FindSpendingOverviewUsecase(SpendingQueryPort port) {
        this.port = port;
    }

    @Override
    public SpendingQueries.Overview execute(SpendingQueries.Filter entry) {
        return port.overview(entry, RANKING_LIMIT);
    }
}
