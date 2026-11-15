package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lote da fila: cada pedido conclui ou falha sozinho, sem derrubar os demais. */
class ProcessOnDemandQueueUsecaseTest {

    private final List<String> eventos = new ArrayList<>();

    private final OnDemandQueuePort queue = new OnDemandQueuePort() {
        @Override public QueueRequest ask(String recurso, String externalId, int maxPending, boolean canEnqueue) { throw new UnsupportedOperationException(); }
        @Override public List<Input> reserve(int limite) {
            eventos.add("reservar " + limite);
            return List.of(new Input(1, "proposicao", "10", 1), new Input(2, "proposicao", "666", 1),
                    new Input(3, "votacao", "abc", 1), new Input(4, "proposicao", "20", 1));
        }
        @Override public void complete(long requestId, int cargaId) { eventos.add("concluir " + requestId + " carga " + cargaId); }
        @Override public void markFailed(long requestId, String erro) { eventos.add("falhar " + requestId); }
        @Override public int deleteResolved(int dias) { throw new UnsupportedOperationException(); }
    };

    /** DataLoad simulada: devolve 100 + id como id da carga; a proposição 666 não existe na Câmara. */
    private final LoadProposalOnDemandUsecase carga = new LoadProposalOnDemandUsecase(null, null, null) {
        @Override public Integer execute(Integer id) {
            if (id == 666) throw new IllegalStateException("404 da Câmara");
            return 100 + id;
        }
    };

    @Test
    void singleRequestFailureDoesNotStopBatch() {
        int finished = new ProcessOnDemandQueueUsecase(queue, carga).execute(5);

        assertThat(finished).isEqualTo(2);
        assertThat(eventos).containsExactly(
                "reservar 5",
                "concluir 1 carga 110",
                "falhar 2",
                "falhar 3",
                "concluir 4 carga 120");
    }
}
