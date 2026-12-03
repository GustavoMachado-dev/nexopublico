package br.dev.gfmachado.nexopublico.application.usecases.cases.voting;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;
import br.dev.gfmachado.nexopublico.core.port.query.VotingEventQueryPort;
import org.springframework.stereotype.Component;

/** Voting events, filtered and paginated, most recent first. */
@Component
public class ListVotingEventsUsecase implements Usecase<VotingEventQueries.Filter, Page<VotingEventQueries.Listing>> {

    private final VotingEventQueryPort port;

    /** Uses the voting event queries to read the page. */
    public ListVotingEventsUsecase(VotingEventQueryPort port) {
        this.port = port;
    }

    /** Reads the page of voting events that matches the filter. */
    @Override
    public Page<VotingEventQueries.Listing> execute(VotingEventQueries.Filter entry) {
        return port.list(entry);
    }
}
