package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** History of the deputy's party, state and status across all legislative terms. */
@Component
public class FindDeputyTrajectoryUsecase implements Usecase<Integer, List<DeputyQueries.Mandate>> {

    private final DeputyQueryPort port;

    public FindDeputyTrajectoryUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public List<DeputyQueries.Mandate> execute(Integer entry) {
        return port.trajectory(entry);
    }
}
