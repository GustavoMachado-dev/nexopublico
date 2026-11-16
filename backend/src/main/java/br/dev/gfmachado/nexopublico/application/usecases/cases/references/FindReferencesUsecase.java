package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

/** Valid values for the application's filters. */
@Component
public class FindReferencesUsecase implements Usecase<Integer, ReferenceQueries.References> {

    private final ReferencesQueryPort port;

    public FindReferencesUsecase(ReferencesQueryPort port) {
        this.port = port;
    }

    @Override
    public ReferenceQueries.References execute(Integer entry) {
        return port.references(entry);
    }
}
