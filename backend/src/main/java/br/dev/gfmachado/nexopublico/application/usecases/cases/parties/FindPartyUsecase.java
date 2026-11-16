package br.dev.gfmachado.nexopublico.application.usecases.cases.parties;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort;
import org.springframework.stereotype.Component;

/** Party detail in the legislative term: metrics, members, arrivals and departures, caucus size month by month. */
@Component
public class FindPartyUsecase implements Usecase<FindPartyUsecase.Input, PartyQueries.Detail> {

    public record Input(int id, int term) {}

    private final PartyQueryPort port;

    public FindPartyUsecase(PartyQueryPort port) {
        this.port = port;
    }

    @Override
    public PartyQueries.Detail execute(Input input) {
        return port.detail(input.id(), input.term()).orElseThrow(() -> new ResourceNotFoundException("partido", input.id()));
    }
}
