package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.LegislativeProposalQueryPort;
import org.springframework.stereotype.Component;

/** Search de proposições por texto e filtros. */
@Component
public class ListLegislativeProposalsUsecase implements Usecase<LegislativeProposalQueries.Filter, Page<LegislativeProposalQueries.Listing>> {

    private final LegislativeProposalQueryPort porta;

    public ListLegislativeProposalsUsecase(LegislativeProposalQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<LegislativeProposalQueries.Listing> executar(LegislativeProposalQueries.Filter entrada) {
        return porta.listar(entrada);
    }
}
