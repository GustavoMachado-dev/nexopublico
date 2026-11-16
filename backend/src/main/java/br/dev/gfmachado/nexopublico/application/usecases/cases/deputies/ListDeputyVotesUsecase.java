package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** The deputy's votes, alongside the party's and the Government's guidance. */
@Component
public class ListDeputyVotesUsecase implements Usecase<DeputyQueries.VoteFilter, Page<DeputyQueries.Vote>> {

    private final DeputyQueryPort port;

    public ListDeputyVotesUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public Page<DeputyQueries.Vote> execute(DeputyQueries.VoteFilter entry) {
        return port.votes(entry);
    }
}
