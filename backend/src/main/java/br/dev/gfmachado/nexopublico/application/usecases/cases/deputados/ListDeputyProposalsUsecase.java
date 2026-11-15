package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** Proposições de que o deputado é autor. */
@Component
public class ListDeputyProposalsUsecase implements Usecase<DeputyQueries.AuthorshipFilter, Page<DeputyQueries.Authorship>> {

    private final DeputyQueryPort porta;

    public ListDeputyProposalsUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<DeputyQueries.Authorship> executar(DeputyQueries.AuthorshipFilter entrada) {
        return porta.autorias(entrada);
    }
}
