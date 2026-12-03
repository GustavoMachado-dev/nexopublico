package br.dev.gfmachado.nexopublico.application.usecases.cases.proposals;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DataBeingLoadedException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeProposalQueryPort;
import org.springframework.stereotype.Component;

/**
 * Legislative proposal detail: authors, topics, complete processing history and voting events.
 *
 * Proposals with no activity in the loaded years are not in the database. In that case the
 * request enters the on-demand queue and the response is "loading" (202); if the lookup already
 * failed in the last 24 h, "not found".
 *
 * Queue caps: {@value #MAX_PENDING} requests waiting in total (above that, 503) and
 * {@link RequestsPerClient#MAX_PER_HOUR} new requests per client per hour (above that, 429).
 * The quota is only checked when the request would be inserted: an id already in the queue
 * responds "loading", and one that failed recently, "not found", even for a client who
 * exhausted the quota. With 5 requests every 15 s, a full queue drains in about 10 minutes.
 */
@Component
public class FindLegislativeProposalUsecase implements Usecase<FindLegislativeProposalUsecase.Input, LegislativeProposalQueries.Detail> {

    /**
     * Carries the proposal's Chamber id.
     *
     * @param client key of the requester's IP (see IpAddress); null when unknown, and then only
     *     the total cap applies
     */
    public record Input(
        int id,
        String client
    ) {}

    /** Resource name of the proposals in the on-demand queue. */
    static final String RESOURCE = "proposicao";

    /** Requests waiting in the queue above which new ones are refused. */
    static final int MAX_PENDING = 200;

    private final LegislativeProposalQueryPort port;
    private final OnDemandQueuePort queue;
    private final RequestsPerClient byClient;

    /** Receives the proposal queries, the on-demand queue and the per-client request counter. */
    public FindLegislativeProposalUsecase(
        LegislativeProposalQueryPort port,
        OnDemandQueuePort queue,
        RequestsPerClient byClient
    ) {
        this.port = port;
        this.queue = queue;
        this.byClient = byClient;
    }

    /**
     * Reads the proposal's detail; a proposal missing from the database is requested from the
     * Chamber.
     *
     * @throws DataBeingLoadedException (202) when the proposal is in the queue
     * @throws ResourceNotFoundException (404) when the lookup failed in the last 24 h
     * @throws ServiceBusyException (503) when the queue is full
     * @throws LimitExceededException (429) when the client used up its hourly quota
     */
    @Override
    public LegislativeProposalQueries.Detail execute(Input input) {
        return port.detail(input.id()).orElseThrow(() -> requestFromChamber(input));
    }

    /** Asks the queue for the proposal and turns the answer into the error that answers the request. */
    private RuntimeException requestFromChamber(Input input) {
        OnDemandQueuePort.QueueRequest answer = askQueue(input);

        return switch (answer) {
            case FAILED_RECENTLY -> new ResourceNotFoundException("proposição", input.id());
            case QUEUE_FULL -> new ServiceBusyException(
                "Há muitas proposições sendo pedidas à Câmara agora. Tente de novo em alguns minutos.",
                120
            );
            case QUEUED, ALREADY_QUEUED -> new DataBeingLoadedException("proposição", input.id());
            case NO_QUOTA -> new LimitExceededException(
                "Este endereço IP atingiu o máximo de " + RequestsPerClient.MAX_PER_HOUR
                    + " proposições pedidas à Câmara por hora. Tente de novo mais tarde.",
                600
            );
        };
    }

    /**
     * Reserves one of the client's requests before asking the queue, and gives it back unless the
     * proposal was queued, also when the queue fails. Without a reservation the queue refuses only
     * a new request: an id already queued or failed recently gets its usual answer.
     */
    private OnDemandQueuePort.QueueRequest askQueue(Input input) {
        boolean reserved = byClient.reserve(input.client());
        OnDemandQueuePort.QueueRequest answer = null;

        try {
            answer = queue.ask(
                RESOURCE,
                String.valueOf(input.id()),
                MAX_PENDING,
                reserved
            );
            return answer;
        } finally {
            if (reserved && answer != OnDemandQueuePort.QueueRequest.QUEUED) {
                byClient.release(input.client());
            }
        }
    }
}
