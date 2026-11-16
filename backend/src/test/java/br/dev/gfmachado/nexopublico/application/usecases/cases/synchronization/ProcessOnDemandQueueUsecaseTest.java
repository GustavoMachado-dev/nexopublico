package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Queue batch: each request completes or fails on its own, without bringing down the others. */
class ProcessOnDemandQueueUsecaseTest {

    private final List<String> events = new ArrayList<>();

    private final OnDemandQueuePort queue = new OnDemandQueuePort() {
        @Override public QueueRequest ask(String resource, String externalId, int maxPending, boolean canEnqueue) { throw new UnsupportedOperationException(); }
        @Override public List<Input> reserve(int limit) {
            events.add("reservar " + limit);
            return List.of(new Input(1, "proposicao", "10", 1), new Input(2, "proposicao", "666", 1),
                    new Input(3, "votacao", "abc", 1), new Input(4, "proposicao", "20", 1));
        }
        @Override public void complete(long requestId, int loadId) { events.add("concluir " + requestId + " carga " + loadId); }
        @Override public void markFailed(long requestId, String error) { events.add("falhar " + requestId); }
        @Override public int deleteResolved(int days) { throw new UnsupportedOperationException(); }
    };

    /** Simulated data load: returns 100 + id as the data load id; proposal 666 does not exist at the Chamber. */
    private final LoadProposalOnDemandUsecase load = new LoadProposalOnDemandUsecase(null, null, null) {
        @Override public Integer execute(Integer id) {
            if (id == 666) throw new IllegalStateException("404 da Câmara");
            return 100 + id;
        }
    };

    @Test
    void singleRequestFailureDoesNotStopBatch() {
        int finished = new ProcessOnDemandQueueUsecase(queue, load).execute(5);

        assertThat(finished).isEqualTo(2);
        assertThat(events).containsExactly(
                "reservar 5",
                "concluir 1 carga 110",
                "falhar 2",
                "falhar 3",
                "concluir 4 carga 120");
    }
}
