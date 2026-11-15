package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.springframework.stereotype.Component;

/**
 * Apaga da fila sob demanda os pedidos resolvidos (concluídos ou que falharam) há mais de N dias. A fila só
 * precisa deles por 24 h (para não repetir um pedido que falhou); o histórico das cargas fica em controle.carga.
 *
 * @return quantos pedidos foram apagados.
 */
@Component
public class CleanUpOnDemandQueueUsecase implements Usecase<Integer, Integer> {

    private final OnDemandQueuePort queue;

    public CleanUpOnDemandQueueUsecase(OnDemandQueuePort queue) {
        this.queue = queue;
    }

    @Override
    public Integer execute(Integer dias) {
        return queue.deleteResolved(dias);
    }
}
