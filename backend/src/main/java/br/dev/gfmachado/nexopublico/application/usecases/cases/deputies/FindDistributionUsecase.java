package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Values of each metric among the deputies of the legislative term, to compare one deputy with
 * all of them (the scale of the metric cards). It is the same basis as the Chamber medians.
 */
@Component
public class FindDistributionUsecase implements Usecase<Integer, DeputyQueries.Distribution> {

    private final DeputyQueryPort port;

    /** Uses the deputy queries to read the distribution. */
    public FindDistributionUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    /** Reads the distribution of the metrics in the legislative term. */
    @Override
    public DeputyQueries.Distribution execute(Integer term) {
        return port.distribution(term);
    }
}
