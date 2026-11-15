package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.core.exception.DataBeingLoadedException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import br.dev.gfmachado.nexopublico.core.port.consulta.LegislativeProposalQueryPort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Proposição fora do banco vira pedido na fila sob demanda: sem banco, sem Spring. */
class FindLegislativeProposalUsecaseTest {

    private static final LegislativeProposalQueries.Detail DETALHE = new LegislativeProposalQueries.Detail(
            2_000_000, "PL 1/2024", "PL", "Projeto de Lei", 1, 2024, "Ementa", null, null, null, null, null,
            null, null, null, null, null, 0, List.of(), List.of(), List.of(), List.of());

    private final List<String> solicitados = new ArrayList<>();
    private OnDemandQueuePort.QueueRequest respostaDaFila = OnDemandQueuePort.QueueRequest.ENFILEIRADO;

    private final OnDemandQueuePort fila = new OnDemandQueuePort() {
        // Como o adaptador: sem cota, só o pedido que seria inserido é recusado.
        @Override public QueueRequest solicitar(String recurso, String idExterno, int maximoPendentes, boolean podeEnfileirar) {
            if (respostaDaFila == QueueRequest.ENFILEIRADO && !podeEnfileirar) return QueueRequest.SEM_COTA;
            if (respostaDaFila == QueueRequest.ENFILEIRADO) solicitados.add(recurso + ":" + idExterno);
            return respostaDaFila;
        }
        @Override public List<Input> reservar(int limite) { throw new UnsupportedOperationException(); }
        @Override public void concluir(long pedidoId, int cargaId) { throw new UnsupportedOperationException(); }
        @Override public void falhar(long pedidoId, String erro) { throw new UnsupportedOperationException(); }
        @Override public int apagarResolvidos(int dias) { throw new UnsupportedOperationException(); }
    };

    private final LegislativeProposalQueryPort consultas = new LegislativeProposalQueryPort() {
        @Override public Page<LegislativeProposalQueries.Listing> listar(LegislativeProposalQueries.Filter f) {
            throw new UnsupportedOperationException();
        }
        @Override public Optional<LegislativeProposalQueries.Detail> detalhe(int id) {
            return id == DETALHE.id() ? Optional.of(DETALHE) : Optional.empty();
        }
    };

    private final FindLegislativeProposalUsecase usecase = new FindLegislativeProposalUsecase(consultas, fila, new RequestsPerClient());

    @Test
    void noBancoNaoMexeNaFila() {
        assertThat(usecase.executar(new FindLegislativeProposalUsecase.Input(2_000_000, "203.0.113.1"))).isSameAs(DETALHE);
        assertThat(solicitados).isEmpty();
    }

    @Test
    void foraDoBancoEnfileiraERespondeEmCarga() {
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(DataBeingLoadedException.class);
        assertThat(solicitados).containsExactly("proposicao:123");
    }

    @Test
    void jaNaFilaTambemRespondeEmCarga() {
        respostaDaFila = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(DataBeingLoadedException.class);
    }

    @Test
    void filaCheiaDa503() {
        respostaDaFila = OnDemandQueuePort.QueueRequest.FILA_CHEIA;
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(ServiceBusyException.class);
    }

    @Test
    void clienteTemTetoDePedidosNovosPorHora() {
        for (int i = 0; i < RequestsPerClient.MAXIMO_POR_HORA; i++) {
            int id = 1000 + i;
            assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(id, "203.0.113.2")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(2000, "203.0.113.2")))
                .isInstanceOf(LimitExceededException.class);
        assertThat(solicitados).hasSize(RequestsPerClient.MAXIMO_POR_HORA);

        // Outro cliente e o detalhe do que já está no banco continuam disponíveis.
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(2000, "203.0.113.3")))
                .isInstanceOf(DataBeingLoadedException.class);
        assertThat(usecase.executar(new FindLegislativeProposalUsecase.Input(2_000_000, "203.0.113.2"))).isSameAs(DETALHE);
    }

    @Test
    void pedidoQueJaEstavaNaFilaNaoContaParaOCliente() {
        respostaDaFila = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        for (int i = 0; i < RequestsPerClient.MAXIMO_POR_HORA + 5; i++) {
            assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(123, "203.0.113.4")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
    }

    @Test
    void clienteSemCotaAindaAcompanhaOQueJaEstaNaFila() {
        for (int i = 0; i < RequestsPerClient.MAXIMO_POR_HORA; i++) {
            int id = 3000 + i;
            assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(id, "203.0.113.5")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(3999, "203.0.113.5")))
                .isInstanceOf(LimitExceededException.class);

        respostaDaFila = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(3000, "203.0.113.5")))
                .isInstanceOf(DataBeingLoadedException.class);
        respostaDaFila = OnDemandQueuePort.QueueRequest.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(3001, "203.0.113.5")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void falhaRecenteViraNaoEncontrado() {
        respostaDaFila = OnDemandQueuePort.QueueRequest.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.executar(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
