package br.dev.gfmachado.nexopublico.application.usecases.cases.bodies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Órgãos (comissões etc.) filtrados e paginados. */
@Component
public class ListLegislativeBodiesUsecase implements Usecase<LegislativeBodyQueries.Filter, Page<LegislativeBodyQueries.Listing>> {

    private final LegislativeBodyQueryPort porta;

    public ListLegislativeBodiesUsecase(LegislativeBodyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<LegislativeBodyQueries.Listing> executar(LegislativeBodyQueries.Filter entrada) {
        return porta.listar(entrada);
    }
}
