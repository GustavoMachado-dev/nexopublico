package br.dev.gfmachado.nexopublico.application.usecases.cases.spending;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Allowance (CEAP) spending overview: totals, monthly series, categories, top deputies and parties. */
@Component
public class FindSpendingOverviewUsecase implements Usecase<SpendingQueries.Filter, SpendingQueries.Overview> {

    /** Size of the deputy ranking. */
    static final int RANKING_LIMIT = 20;

    private final SpendingQueryPort port;

    /** Uses the spending queries to read the overview. */
    public FindSpendingOverviewUsecase(SpendingQueryPort port) {
        this.port = port;
    }

    /** Reads the overview that matches the filter, with the top {@value #RANKING_LIMIT} deputies. */
    @Override
    public SpendingQueries.Overview execute(SpendingQueries.Filter entry) {
        return port.overview(entry, RANKING_LIMIT);
    }
}
