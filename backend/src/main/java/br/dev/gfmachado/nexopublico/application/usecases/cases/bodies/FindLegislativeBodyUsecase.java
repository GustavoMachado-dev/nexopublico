package br.dev.gfmachado.nexopublico.application.usecases.cases.bodies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Legislative body detail: current members, meetings and attendance in the year, stalled proposals. */
@Component
public class FindLegislativeBodyUsecase implements Usecase<FindLegislativeBodyUsecase.Input, LegislativeBodyQueries.Detail> {

    /** Carries the body's id and the year of the meetings and attendance. */
    public record Input(
        int id,
        int year
    ) {}

    private final LegislativeBodyQueryPort port;

    /** Uses the legislative body queries to read the detail. */
    public FindLegislativeBodyUsecase(LegislativeBodyQueryPort port) {
        this.port = port;
    }

    /**
     * Reads the body's detail in the year.
     *
     * @throws ResourceNotFoundException (404) when the body does not exist
     */
    @Override
    public LegislativeBodyQueries.Detail execute(Input input) {
        return (
            port.detail(input.id(), input.year())
            .orElseThrow(() -> new ResourceNotFoundException("órgão", input.id()))
        );
    }
}
