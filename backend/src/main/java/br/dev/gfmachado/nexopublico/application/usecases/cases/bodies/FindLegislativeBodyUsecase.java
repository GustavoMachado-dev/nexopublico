package br.dev.gfmachado.nexopublico.application.usecases.cases.bodies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Detail do órgão: membros atuais, reuniões e presença no ano, proposições paradas. */
@Component
public class FindLegislativeBodyUsecase implements Usecase<FindLegislativeBodyUsecase.Input, LegislativeBodyQueries.Detail> {

    public record Input(int id, int year) {}

    private final LegislativeBodyQueryPort port;

    public FindLegislativeBodyUsecase(LegislativeBodyQueryPort port) {
        this.port = port;
    }

    @Override
    public LegislativeBodyQueries.Detail execute(Input input) {
        return port.detail(input.id(), input.year()).orElseThrow(() -> new ResourceNotFoundException("órgão", input.id()));
    }
}
