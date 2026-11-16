package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Most recent data loads ({@code controle.carga}), for administration. */
@Component
public class ListDataLoadsUsecase implements Usecase<Integer, List<ReferenceQueries.DataLoad>> {

    private final ReferencesQueryPort port;

    public ListDataLoadsUsecase(ReferencesQueryPort port) {
        this.port = port;
    }

    @Override
    public List<ReferenceQueries.DataLoad> execute(Integer entry) {
        return port.recentLoads(entry);
    }
}
