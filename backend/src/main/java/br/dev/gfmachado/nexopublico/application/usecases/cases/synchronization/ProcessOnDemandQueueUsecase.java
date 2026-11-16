package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Processes a batch of the on-demand queue: reserves up to N requests and executes each one. A failure marks only
 * that request; the others proceed.
 *
 * @return how many requests were completed.
 */
@Component
public class ProcessOnDemandQueueUsecase implements Usecase<Integer, Integer> {

    private static final Logger log = LoggerFactory.getLogger(ProcessOnDemandQueueUsecase.class);

    private final OnDemandQueuePort queue;
    private final LoadProposalOnDemandUsecase proposal;

    public ProcessOnDemandQueueUsecase(OnDemandQueuePort queue, LoadProposalOnDemandUsecase proposal) {
        this.queue = queue;
        this.proposal = proposal;
    }

    @Override
    public Integer execute(Integer limit) {
        List<OnDemandQueuePort.Input> requests = queue.reserve(limit);
        int finished = 0;
        for (OnDemandQueuePort.Input p : requests) {
            try {
                if (!"proposicao".equals(p.resource())) throw new IllegalArgumentException("Recurso sem carga sob demanda: " + p.resource());
                int loadId = proposal.execute(Integer.valueOf(p.externalId()));
                queue.complete(p.id(), loadId);
                finished++;
            } catch (RuntimeException e) {
                log.warn("Request {} ({} {}) failed: {}", p.id(), p.resource(), p.externalId(), e.toString());
                queue.markFailed(p.id(), e.toString());
            }
        }
        return finished;
    }
}
