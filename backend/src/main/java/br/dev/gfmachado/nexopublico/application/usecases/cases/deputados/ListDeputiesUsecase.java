package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** Lista de deputados de uma legislatura, filtrada, ordenada e paginada, com as métricas. */
@Component
public class ListDeputiesUsecase implements Usecase<DeputyQueries.Filter, Page<DeputyQueries.Listing>> {

    private final DeputyQueryPort porta;

    public ListDeputiesUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<DeputyQueries.Listing> executar(DeputyQueries.Filter entrada) {
        return porta.listar(entrada);
    }
}
