package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** Votos do deputado, com as orientações do partido e do Governo ao lado. */
@Component
public class ListDeputyVotesUsecase implements Usecase<DeputyQueries.VoteFilter, Page<DeputyQueries.Vote>> {

    private final DeputyQueryPort porta;

    public ListDeputyVotesUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<DeputyQueries.Vote> executar(DeputyQueries.VoteFilter entrada) {
        return porta.votos(entrada);
    }
}
