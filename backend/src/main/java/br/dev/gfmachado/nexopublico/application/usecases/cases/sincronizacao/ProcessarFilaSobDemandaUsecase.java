package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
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
public class ProcessarFilaSobDemandaUsecase implements Usecase<Integer, Integer> {

    private static final Logger log = LoggerFactory.getLogger(ProcessarFilaSobDemandaUsecase.class);

    private final FilaSobDemandaPorta fila;
    private final CarregarProposicaoSobDemandaUsecase proposicao;

    public ProcessarFilaSobDemandaUsecase(FilaSobDemandaPorta fila, CarregarProposicaoSobDemandaUsecase proposicao) {
        this.fila = fila;
        this.proposicao = proposicao;
    }

    @Override
    public Integer executar(Integer limite) {
        List<FilaSobDemandaPorta.Pedido> pedidos = fila.reservar(limite);
        int concluidos = 0;
        for (FilaSobDemandaPorta.Pedido p : pedidos) {
            try {
                if (!"proposicao".equals(p.recurso())) throw new IllegalArgumentException("Recurso sem carga sob demanda: " + p.recurso());
                int cargaId = proposicao.executar(Integer.valueOf(p.idExterno()));
                fila.concluir(p.id(), cargaId);
                concluidos++;
            } catch (RuntimeException e) {
                log.warn("Pedido {} ({} {}) falhou: {}", p.id(), p.recurso(), p.idExterno(), e.toString());
                fila.falhar(p.id(), e.toString());
            }
        }
        return concluidos;
    }
}
