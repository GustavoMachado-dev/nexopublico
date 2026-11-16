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
 * Proposals with no activity in the loaded years are not in the database. In that case the request enters the
 * on-demand queue and the response is "loading" (202); if the lookup already failed in the last 24 h, "not found".
 *
 * Queue caps: {@value #MAX_PENDING} requests waiting in total (above that, 503) and
 * {@link RequestsPerClient#MAX_PER_HOUR} new requests per client per hour (above that, 429). The quota is only
 * checked when the request would be inserted: an id already in the queue responds "loading", and one that failed
 * recently, "not found", even for a client who exhausted the quota. With 5 requests every
 * 15 s, a full queue drains in about 10 minutes.
 *
 * @param client Key of the requester's IP (see IpAddress); null when unknown, and then only the total cap applies.
 */
@Component
public class FindLegislativeProposalUsecase implements Usecase<FindLegislativeProposalUsecase.Input, LegislativeProposalQueries.Detail> {

    public record Input(int id, String client) {}

    static final String RESOURCE = "proposicao";
    static final int MAX_PENDING = 200;

    private final LegislativeProposalQueryPort port;
    private final OnDemandQueuePort queue;
    private final RequestsPerClient byClient;

    public FindLegislativeProposalUsecase(LegislativeProposalQueryPort port, OnDemandQueuePort queue, RequestsPerClient byClient) {
        this.port = port;
        this.queue = queue;
        this.byClient = byClient;
    }

    @Override
    public LegislativeProposalQueries.Detail execute(Input input) {
        return port.detail(input.id()).orElseThrow(() -> requestFromChamber(input));
    }

    private RuntimeException requestFromChamber(Input input) {
        boolean canRequest = byClient.canRequest(input.client());
        return switch (queue.ask(RESOURCE, String.valueOf(input.id()), MAX_PENDING, canRequest)) {
            case FALHOU_RECENTEMENTE -> new ResourceNotFoundException("proposição", input.id());
            case FILA_CHEIA -> new ServiceBusyException(
                    "Há muitas proposições sendo pedidas à Câmara agora. Tente de novo em alguns minutos.", 120);
            case ENFILEIRADO -> {
                byClient.register(input.client());
                yield new DataBeingLoadedException("proposição", input.id());
            }
            case JA_NA_FILA -> new DataBeingLoadedException("proposição", input.id());
            case SEM_COTA -> new LimitExceededException("Este endereço IP atingiu o máximo de "
                    + RequestsPerClient.MAX_PER_HOUR + " proposições pedidas à Câmara por hora. Tente de novo mais tarde.", 600);
        };
    }
}
