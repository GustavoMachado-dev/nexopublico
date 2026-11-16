package br.dev.gfmachado.nexopublico.application.usecases.cases.proposals;

import br.dev.gfmachado.nexopublico.core.exception.DataBeingLoadedException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeProposalQueryPort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A legislative proposal not in the database becomes an on-demand queue request: no database, no Spring. */
class FindLegislativeProposalUsecaseTest {

    private static final LegislativeProposalQueries.Detail DETALHE = new LegislativeProposalQueries.Detail(
            2_000_000, "PL 1/2024", "PL", "Projeto de Lei", 1, 2024, "Ementa", null, null, null, null, null,
            null, null, null, null, null, 0, List.of(), List.of(), List.of(), List.of());

    private final List<String> requested = new ArrayList<>();
    private OnDemandQueuePort.QueueRequest queueReply = OnDemandQueuePort.QueueRequest.ENFILEIRADO;

    private final OnDemandQueuePort queue = new OnDemandQueuePort() {
        // Like the adapter: without quota, only the request that would be inserted is refused.
        @Override public QueueRequest ask(String resource, String externalId, int maxPending, boolean canEnqueue) {
            if (queueReply == QueueRequest.ENFILEIRADO && !canEnqueue) return QueueRequest.SEM_COTA;
            if (queueReply == QueueRequest.ENFILEIRADO) requested.add(resource + ":" + externalId);
            return queueReply;
        }
        @Override public List<Input> reserve(int limit) { throw new UnsupportedOperationException(); }
        @Override public void complete(long requestId, int loadId) { throw new UnsupportedOperationException(); }
        @Override public void markFailed(long requestId, String error) { throw new UnsupportedOperationException(); }
        @Override public int deleteResolved(int days) { throw new UnsupportedOperationException(); }
    };

    private final LegislativeProposalQueryPort queries = new LegislativeProposalQueryPort() {
        @Override public Page<LegislativeProposalQueries.Listing> list(LegislativeProposalQueries.Filter f) {
            throw new UnsupportedOperationException();
        }
        @Override public Optional<LegislativeProposalQueries.Detail> detail(int id) {
            return id == DETALHE.id() ? Optional.of(DETALHE) : Optional.empty();
        }
    };

    private final FindLegislativeProposalUsecase usecase = new FindLegislativeProposalUsecase(queries, queue, new RequestsPerClient());

    @Test
    void inDatabaseDoesNotTouchQueue() {
        assertThat(usecase.execute(new FindLegislativeProposalUsecase.Input(2_000_000, "203.0.113.1"))).isSameAs(DETALHE);
        assertThat(requested).isEmpty();
    }

    @Test
    void outsideDatabaseEnqueuesAndRespondsLoading() {
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(DataBeingLoadedException.class);
        assertThat(requested).containsExactly("proposicao:123");
    }

    @Test
    void alreadyQueuedAlsoRespondsLoading() {
        queueReply = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(DataBeingLoadedException.class);
    }

    @Test
    void fullQueueReturns503() {
        queueReply = OnDemandQueuePort.QueueRequest.FILA_CHEIA;
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(ServiceBusyException.class);
    }

    @Test
    void clientHasHourlyNewRequestCap() {
        for (int i = 0; i < RequestsPerClient.MAX_PER_HOUR; i++) {
            int id = 1000 + i;
            assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(id, "203.0.113.2")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(2000, "203.0.113.2")))
                .isInstanceOf(LimitExceededException.class);
        assertThat(requested).hasSize(RequestsPerClient.MAX_PER_HOUR);

        // Another client, and the detail of what is already in the database, remain available.
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(2000, "203.0.113.3")))
                .isInstanceOf(DataBeingLoadedException.class);
        assertThat(usecase.execute(new FindLegislativeProposalUsecase.Input(2_000_000, "203.0.113.2"))).isSameAs(DETALHE);
    }

    @Test
    void alreadyQueuedRequestDoesNotCountForClient() {
        queueReply = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        for (int i = 0; i < RequestsPerClient.MAX_PER_HOUR + 5; i++) {
            assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(123, "203.0.113.4")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
    }

    @Test
    void clientWithoutQuotaStillTracksQueuedItems() {
        for (int i = 0; i < RequestsPerClient.MAX_PER_HOUR; i++) {
            int id = 3000 + i;
            assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(id, "203.0.113.5")))
                    .isInstanceOf(DataBeingLoadedException.class);
        }
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(3999, "203.0.113.5")))
                .isInstanceOf(LimitExceededException.class);

        queueReply = OnDemandQueuePort.QueueRequest.JA_NA_FILA;
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(3000, "203.0.113.5")))
                .isInstanceOf(DataBeingLoadedException.class);
        queueReply = OnDemandQueuePort.QueueRequest.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(3001, "203.0.113.5")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void recentFailureBecomesNotFound() {
        queueReply = OnDemandQueuePort.QueueRequest.FALHOU_RECENTEMENTE;
        assertThatThrownBy(() -> usecase.execute(new FindLegislativeProposalUsecase.Input(123, "203.0.113.1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
