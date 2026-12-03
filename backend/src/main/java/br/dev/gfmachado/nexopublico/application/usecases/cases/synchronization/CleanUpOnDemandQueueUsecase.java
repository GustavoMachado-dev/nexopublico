package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.springframework.stereotype.Component;

/**
 * Deletes from the on-demand queue the requests resolved (completed or failed) more than N days
 * ago. The queue only needs them for 24 h (so as not to repeat a failed request); the data load
 * history lives in {@code controle.carga}.
 */
@Component
public class CleanUpOnDemandQueueUsecase implements Usecase<Integer, Integer> {

    private final OnDemandQueuePort queue;

    /** Uses the on-demand queue to delete the requests. */
    public CleanUpOnDemandQueueUsecase(OnDemandQueuePort queue) {
        this.queue = queue;
    }

    /**
     * Deletes the requests resolved more than {@code days} days ago.
     *
     * @return how many requests were deleted
     */
    @Override
    public Integer execute(Integer days) {
        return queue.deleteResolved(days);
    }
}
