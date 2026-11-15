package br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotingEventQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.VotingEventQueryPort;
import org.springframework.stereotype.Component;

/** Votações filtradas e paginadas, mais recentes primeiro. */
@Component
public class ListVotingEventsUsecase implements Usecase<VotingEventQueries.Filter, Page<VotingEventQueries.Listing>> {

    private final VotingEventQueryPort porta;

    public ListVotingEventsUsecase(VotingEventQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<VotingEventQueries.Listing> executar(VotingEventQueries.Filter entrada) {
        return porta.listar(entrada);
    }
}
