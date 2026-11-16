package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** Legislative proposals authored by the deputy. */
@Component
public class ListDeputyProposalsUsecase implements Usecase<DeputyQueries.AuthorshipFilter, Page<DeputyQueries.Authorship>> {

    private final DeputyQueryPort port;

    public ListDeputyProposalsUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public Page<DeputyQueries.Authorship> execute(DeputyQueries.AuthorshipFilter entry) {
        return port.authorships(entry);
    }
}
