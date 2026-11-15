package br.dev.gfmachado.nexopublico.core.port;

import java.util.List;

/** Fila de itens a buscar na API da Câmara porque alguém pediu (controle.fila_sob_demanda). */
public interface OnDemandQueuePort {

    enum QueueRequest {
        ENFILEIRADO,
        JA_NA_FILA,
        /** Falhou nas últimas 24 h (ex.: não existe na Câmara); não é enfileirado de novo. */
        FALHOU_RECENTEMENTE,
        /** Já há {@code maxPending} pedidos esperando; não é enfileirado. */
        FILA_CHEIA,
        /** Seria enfileirado, mas {@code canEnqueue} era falso (quem pediu esgotou a própria cota). */
        SEM_COTA
    }

    record Input(long id, String recurso, String externalId, int tentativas) {}

    /**
     * Enfileira o pedido, se não estiver na fila e houver menos de {@code maxPending} esperando.
     * Com {@code canEnqueue} falso, um pedido que já está na fila ou falhou há pouco tem a mesma resposta,
     * e um pedido novo recebe SEM_COTA sem ser inserido.
     */
    QueueRequest ask(String recurso, String externalId, int maxPending, boolean canEnqueue);

    /** Reserva até {@code limite} pedidos pendentes (marcando-os como PROCESSANDO), sem disputar com outra instância. */
    List<Input> reserve(int limite);

    void complete(long requestId, int cargaId);

    void markFailed(long requestId, String erro);

    /** Apaga os pedidos concluídos ou que falharam há mais de {@code dias}; devolve quantos. */
    int deleteResolved(int dias);
}
