package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.core.exception.DadoEmCargaException;
import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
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
        // Como o adaptador: sem cota, só o pedido que seria inserido é recusado.
        @Override public Solicitacao solicitar(String recurso, String idExterno, int maximoPendentes, boolean podeEnfileirar) {
            if (respostaDaFila == Solicitacao.ENFILEIRADO && !podeEnfileirar) return Solicitacao.SEM_COTA;
            if (respostaDaFila == Solicitacao.ENFILEIRADO) solicitados.add(recurso + ":" + idExterno);
            return respostaDaFila;
        }
        @Override public List<Pedido> reservar(int limite) { throw new UnsupportedOperationException(); }
        @Override public void concluir(long pedidoId, int cargaId) { throw new UnsupportedOperationException(); }
        @Override public void falhar(long pedidoId, String erro) { throw new UnsupportedOperationException(); }
        @Override public int apagarResolvidos(int dias) { throw new UnsupportedOperationException(); }
    };

    private final ConsultaProposicoesPorta consultas = new ConsultaProposicoesPorta() {
        @Override public Pagina<ProposicoesConsulta.Listagem> listar(ProposicoesConsulta.Filtro f) {
            throw new UnsupportedOperationException();
        }
        @Override public Optional<ProposicoesConsulta.Detalhe> detalhe(int id) {
            return id == DETALHE.id() ? Optional.of(DETALHE) : Optional.empty();
        }
    };

    private final BuscarProposicaoUsecase usecase = new BuscarProposicaoUsecase(consultas, fila, new PedidosPorCliente());

    @Test
    void noBancoNaoMexeNaFila() {
        assertThat(usecase.executar(new BuscarProposicaoUsecase.Pedido(2_000_000, "203.0.113.1"))).isSameAs(DETALHE);
        assertThat(solicitados).isEmpty();
    }

    @Test
    void foraDoBancoEnfileiraERespondeEmCarga() {
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123, "203.0.113.1")))
                .isInstanceOf(DadoEmCargaException.class);
        assertThat(solicitados).containsExactly("proposicao:123");
    }

    @Test
    void jaNaFilaTambemRespondeEmCarga() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123, "203.0.113.1")))
                .isInstanceOf(DadoEmCargaException.class);
    }

    @Test
    void filaCheiaDa503() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.FILA_CHEIA;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123, "203.0.113.1")))
                .isInstanceOf(ServicoOcupadoException.class);
    }

    @Test
    void clienteTemTetoDePedidosNovosPorHora() {
        for (int i = 0; i < PedidosPorCliente.MAXIMO_POR_HORA; i++) {
            int id = 1000 + i;
            assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(id, "203.0.113.2")))
                    .isInstanceOf(DadoEmCargaException.class);
        }
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(2000, "203.0.113.2")))
                .isInstanceOf(LimiteExcedidoException.class);
        assertThat(solicitados).hasSize(PedidosPorCliente.MAXIMO_POR_HORA);

        // Outro cliente e o detalhe do que já está no banco continuam disponíveis.
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(2000, "203.0.113.3")))
                .isInstanceOf(DadoEmCargaException.class);
        assertThat(usecase.executar(new BuscarProposicaoUsecase.Pedido(2_000_000, "203.0.113.2"))).isSameAs(DETALHE);
    }

    @Test
    void pedidoQueJaEstavaNaFilaNaoContaParaOCliente() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.JA_NA_FILA;
        for (int i = 0; i < PedidosPorCliente.MAXIMO_POR_HORA + 5; i++) {
            assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123, "203.0.113.4")))
                    .isInstanceOf(DadoEmCargaException.class);
        }
    }

    @Test
    void clienteSemCotaAindaAcompanhaOQueJaEstaNaFila() {
        for (int i = 0; i < PedidosPorCliente.MAXIMO_POR_HORA; i++) {
            int id = 3000 + i;
            assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(id, "203.0.113.5")))
                    .isInstanceOf(DadoEmCargaException.class);
        }
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(3999, "203.0.113.5")))
                .isInstanceOf(LimiteExcedidoException.class);

        respostaDaFila = FilaSobDemandaPorta.Solicitacao.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(3000, "203.0.113.5")))
                .isInstanceOf(DadoEmCargaException.class);
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(3001, "203.0.113.5")))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void falhaRecenteViraNaoEncontrado() {
        respostaDaFila = FilaSobDemandaPorta.Solicitacao.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.executar(new BuscarProposicaoUsecase.Pedido(123, "203.0.113.1")))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
