package br.dev.gfmachado.nexopublico.application.usecases.cases.fronts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ParliamentaryFrontQueryPort;
import org.springframework.stereotype.Component;

/** Parliamentary front detail with members and composition by party. */
@Component
public class FindParliamentaryFrontUsecase implements Usecase<FindParliamentaryFrontUsecase.Input, ParliamentaryFrontQueries.Detail> {

    /** Carries the front's id. */
    public record Input(
        int id
    ) {}

    private final ParliamentaryFrontQueryPort port;

    /** Uses the parliamentary front queries to read the detail. */
    public FindParliamentaryFrontUsecase(ParliamentaryFrontQueryPort port) {
        this.port = port;
    }

    /**
     * Reads the front's detail.
     *
     * @throws ResourceNotFoundException (404) when the front does not exist
     */
    @Override
    public ParliamentaryFrontQueries.Detail execute(Input input) {
        return (
            port.detail(input.id())
            .orElseThrow(() -> new ResourceNotFoundException("frente", input.id()))
        );
    }
}
