package br.dev.gfmachado.nexopublico.application.usecases.cases.parties;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort;
import org.springframework.stereotype.Component;

/** Party detail in the legislative term: metrics, members, arrivals and departures, caucus size month by month. */
@Component
public class FindPartyUsecase implements Usecase<FindPartyUsecase.Input, PartyQueries.Detail> {

    /** Carries the party's id and the legislative term. */
    public record Input(
        int id,
        int term
    ) {}

    private final PartyQueryPort port;

    /** Uses the party queries to read the detail. */
    public FindPartyUsecase(PartyQueryPort port) {
        this.port = port;
    }

    /**
     * Reads the party's detail in the term.
     *
     * @throws ResourceNotFoundException (404) when the party does not exist
     */
    @Override
    public PartyQueries.Detail execute(Input input) {
        return (
            port.detail(input.id(), input.term())
            .orElseThrow(() -> new ResourceNotFoundException("partido", input.id()))
        );
    }
}
