package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Processa um lote da fila sob demanda: reserva até N pedidos e executa cada um. Uma falha marca só o
 * pedido; os demais seguem.
 *
 * @return quantos pedidos foram concluídos.
 */
@Component
public class ProcessOnDemandQueueUsecase implements Usecase<Integer, Integer> {

    private static final Logger log = LoggerFactory.getLogger(ProcessOnDemandQueueUsecase.class);

    private final OnDemandQueuePort queue;
    private final LoadProposalOnDemandUsecase proposicao;

    public ProcessOnDemandQueueUsecase(OnDemandQueuePort queue, LoadProposalOnDemandUsecase proposicao) {
        this.queue = queue;
        this.proposicao = proposicao;
    }

    @Override
    public Integer execute(Integer limite) {
        List<OnDemandQueuePort.Input> requests = queue.reserve(limite);
        int finished = 0;
        for (OnDemandQueuePort.Input p : requests) {
            try {
                if (!"proposicao".equals(p.recurso())) throw new IllegalArgumentException("Recurso sem carga sob demanda: " + p.recurso());
                int cargaId = proposicao.execute(Integer.valueOf(p.externalId()));
                queue.complete(p.id(), cargaId);
                finished++;
            } catch (RuntimeException e) {
                log.warn("Pedido {} ({} {}) falhou: {}", p.id(), p.recurso(), p.externalId(), e.toString());
                queue.markFailed(p.id(), e.toString());
            }
        }
        return finished;
    }
}
