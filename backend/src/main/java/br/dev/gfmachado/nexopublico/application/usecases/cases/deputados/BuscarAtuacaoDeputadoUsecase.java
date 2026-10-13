package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/** Órgãos (com cargo e período), frentes e relatorias do deputado na legislatura. */
@Component
public class BuscarAtuacaoDeputadoUsecase implements Usecase<BuscarAtuacaoDeputadoUsecase.Pedido, DeputadosConsulta.Atuacao> {

    public record Pedido(int id, int legislatura) {}

    private final ConsultaDeputadosPorta porta;

    public BuscarAtuacaoDeputadoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public DeputadosConsulta.Atuacao executar(Pedido pedido) {
        if (!porta.existe(pedido.id())) throw new RecursoNaoEncontradoException("deputado", pedido.id());
        return porta.atuacao(pedido.id(), pedido.legislatura());
    }
}
