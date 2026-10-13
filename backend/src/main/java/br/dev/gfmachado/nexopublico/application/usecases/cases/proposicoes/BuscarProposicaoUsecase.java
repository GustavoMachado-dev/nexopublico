package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoEmCargaException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaProposicoesPorta;
import org.springframework.stereotype.Component;

/**
 * Detalhe da proposição: autores, temas, tramitação completa e votações.
 *
 * Proposições sem movimentação nos anos carregados não estão no banco. Nesse caso o pedido entra na fila
 * sob demanda e a resposta é "em carga" (202); se a busca já falhou nas últimas 24 h, "não encontrado".
 */
@Component
public class BuscarProposicaoUsecase implements Usecase<BuscarProposicaoUsecase.Pedido, ProposicoesConsulta.Detalhe> {

    public record Pedido(int id) {}

    static final String RECURSO = "proposicao";

    private final ConsultaProposicoesPorta porta;
    private final FilaSobDemandaPorta fila;

    public BuscarProposicaoUsecase(ConsultaProposicoesPorta porta, FilaSobDemandaPorta fila) {
        this.porta = porta;
        this.fila = fila;
    }

    @Override
    public ProposicoesConsulta.Detalhe executar(Pedido pedido) {
        return porta.detalhe(pedido.id()).orElseThrow(() -> {
            FilaSobDemandaPorta.Solicitacao s = fila.solicitar(RECURSO, String.valueOf(pedido.id()));
            return s == FilaSobDemandaPorta.Solicitacao.FALHOU_RECENTEMENTE
                    ? new RecursoNaoEncontradoException("proposição", pedido.id())
                    : new DadoEmCargaException("proposição", pedido.id());
        });
    }
}
