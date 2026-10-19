package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import org.springframework.stereotype.Component;

/**
 * Apaga da fila sob demanda os pedidos resolvidos (concluídos ou que falharam) há mais de N dias. A fila só
 * precisa deles por 24 h (para não repetir um pedido que falhou); o histórico das cargas fica em controle.carga.
 *
 * @return quantos pedidos foram apagados.
 */
@Component
public class LimparFilaSobDemandaUsecase implements Usecase<Integer, Integer> {

    private final FilaSobDemandaPorta fila;

    public LimparFilaSobDemandaUsecase(FilaSobDemandaPorta fila) {
        this.fila = fila;
    }

    @Override
    public Integer executar(Integer dias) {
        return fila.apagarResolvidos(dias);
    }
}
