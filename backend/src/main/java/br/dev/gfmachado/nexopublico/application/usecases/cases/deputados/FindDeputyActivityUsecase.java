package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** Órgãos (com cargo e período), frentes e relatorias do deputado na legislatura. */
@Component
public class FindDeputyActivityUsecase implements Usecase<FindDeputyActivityUsecase.Input, DeputyQueries.Activity> {

    public record Input(int id, int legislatura) {}

    private final DeputyQueryPort porta;

    public FindDeputyActivityUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public DeputyQueries.Activity executar(Input pedido) {
        if (!porta.existe(pedido.id())) throw new ResourceNotFoundException("deputado", pedido.id());
        return porta.atuacao(pedido.id(), pedido.legislatura());
    }
}
