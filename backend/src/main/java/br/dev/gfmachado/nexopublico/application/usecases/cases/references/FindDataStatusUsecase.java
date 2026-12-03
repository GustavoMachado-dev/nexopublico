package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

/** When each dataset was updated and how much is in the database. */
@Component
public class FindDataStatusUsecase implements Usecase<Void, ReferenceQueries.DataStatus> {

    private final ReferencesQueryPort port;

    /** Uses the reference queries to read the status. */
    public FindDataStatusUsecase(ReferencesQueryPort port) {
        this.port = port;
    }

    /** Reads the status of each dataset. */
    @Override
    public ReferenceQueries.DataStatus execute(Void entry) {
        return port.dataStatus();
    }
}
