package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaGastosPorta;
import org.springframework.stereotype.Component;

/** Detalhe do fornecedor no ano: deputados que pagaram, série mensal e categorias. */
@Component
public class BuscarFornecedorUsecase implements Usecase<BuscarFornecedorUsecase.Pedido, GastosConsulta.FornecedorDetalhe> {

    public record Pedido(int id, int ano) {}

    private final ConsultaGastosPorta porta;

    public BuscarFornecedorUsecase(ConsultaGastosPorta porta) {
        this.porta = porta;
    }

    @Override
    public GastosConsulta.FornecedorDetalhe executar(Pedido pedido) {
        return porta.fornecedor(pedido.id(), pedido.ano()).orElseThrow(() -> new RecursoNaoEncontradoException("fornecedor", pedido.id()));
    }
}
