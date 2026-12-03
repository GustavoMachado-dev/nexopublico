package br.dev.gfmachado.nexopublico.application.usecases.cases.parties;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Parties of the legislative term with caucus size, cohesion, government alignment and spending. */
@Component
public class ListPartiesUsecase implements Usecase<Integer, List<PartyQueries.Listing>> {

    private final PartyQueryPort port;

    /** Uses the party queries to read the list. */
    public ListPartiesUsecase(PartyQueryPort port) {
        this.port = port;
    }

    /** Reads the parties of the legislative term. */
    @Override
    public List<PartyQueries.Listing> execute(Integer entry) {
        return port.list(entry);
    }
}
