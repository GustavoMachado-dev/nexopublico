package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** The deputy's bodies (with role and period), fronts and rapporteur assignments in the legislative term. */
@Component
public class FindDeputyActivityUsecase implements Usecase<FindDeputyActivityUsecase.Input, DeputyQueries.Activity> {

    public record Input(int id, int term) {}

    private final DeputyQueryPort port;

    public FindDeputyActivityUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public DeputyQueries.Activity execute(Input input) {
        if (!port.exists(input.id())) throw new ResourceNotFoundException("deputado", input.id());
        return port.activity(input.id(), input.term());
    }
}
