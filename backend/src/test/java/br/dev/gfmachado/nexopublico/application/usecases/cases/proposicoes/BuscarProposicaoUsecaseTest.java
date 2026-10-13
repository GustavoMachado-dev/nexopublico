package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.core.exception.DadoEmCargaException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaProposicoesPorta;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Proposição fora do banco vira pedido na fila sob demanda: sem banco, sem Spring. */
class BuscarProposicaoUsecaseTest {

    private static final ProposicoesConsulta.Detalhe DETALHE = new ProposicoesConsulta.Detalhe(
            2_000_000, "PL 1/2024", "PL", "Projeto de Lei", 1, 2024, "Ementa", null, null, null, null, null,
            null, null, null, null, null, 0, List.of(), List.of(), List.of(), List.of());

    private final List<String> solicitados = new ArrayList<>();
    private FilaSobDemandaPorta.Solicitacao respostaDaFila = FilaSobDemandaPorta.Solicitacao.ENFILEIRADO;

    private final FilaSobDemandaPorta fila = new FilaSobDemandaPorta() {
        @Override public Solicitacao solicitar(String recurso, String idExterno) {
            solicitados.add(recurso + ":" + idExterno);
            return respostaDaFila;
        }
        @Override public List<Pedido> reservar(int limite) { throw new UnsupportedOperationException(); }
        @Override public void concluir(long pedidoId, int cargaId) { throw new UnsupportedOperationException(); }
        @Override public void falhar(long pedidoId, String erro) { throw new UnsupportedOperationException(); }
    };

    private final ConsultaProposicoesPorta consultas = new ConsultaProposicoesPorta() {
        @Override public Pagina<ProposicoesConsulta.Listagem> listar(ProposicoesConsulta.Filtro f) {
            throw new UnsupportedOperationException();
        }
        @Override public Optional<ProposicoesConsulta.Detalhe> detalhe(int id) {
            return id == DETALHE.id() ? Optional.of(DETALHE) : Optional.empty();
        }
    };

    private final BuscarProposicaoUsecase usecase = new BuscarProposicaoUsecase(consultas, fila);

    @Test
    void noBancoNaoMexeNaFila() {
        assertThat(usecase.executar(new BuscarProposicaoUsecase.Pedido(2_000_000))).isSameAs(DETALHE);
        assertThat(solicitados).isEmpty();
    }

    @Test
    void foraDoBancoEnfileiraERespondeEmCarga() {
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123)))
                .isInstanceOf(DadoEmCargaException.class);
        assertThat(solicitados).containsExactly("proposicao:123");
    }

    @Test
    void jaNaFilaTambemRespondeEmCarga() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123)))
                .isInstanceOf(DadoEmCargaException.class);
    }

    @Test
    void falhaRecenteViraNaoEncontrado() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
