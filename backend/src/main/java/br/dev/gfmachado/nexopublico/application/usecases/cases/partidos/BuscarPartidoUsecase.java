package br.dev.gfmachado.nexopublico.application.usecases.cases.partidos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaPartidosPorta;
import org.springframework.stereotype.Component;

/** Detalhe do partido na legislatura: métricas, membros, entradas e saídas, bancada mês a mês. */
@Component
public class BuscarPartidoUsecase implements Usecase<BuscarPartidoUsecase.Pedido, PartidosConsulta.Detalhe> {

    public record Pedido(int id, int legislatura) {}

    private final ConsultaPartidosPorta porta;

    public BuscarPartidoUsecase(ConsultaPartidosPorta porta) {
        this.porta = porta;
    }

    @Override
    public PartidosConsulta.Detalhe executar(Pedido pedido) {
        return porta.detalhe(pedido.id(), pedido.legislatura()).orElseThrow(() -> new RecursoNaoEncontradoException("partido", pedido.id()));
    }
}
