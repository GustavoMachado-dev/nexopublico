package br.dev.gfmachado.nexopublico.core.port;

import java.util.List;

/** Queue of items to fetch from the Chamber API because someone asked ({@code controle.fila_sob_demanda}). */
public interface OnDemandQueuePort {

    enum QueueRequest {
        ENFILEIRADO,
        JA_NA_FILA,
        /** Failed in the last 24 h (e.g. it does not exist at the Chamber); it is not enqueued again. */
        FALHOU_RECENTEMENTE,
        /** There are already {@code maxPending} requests waiting; it is not enqueued. */
        FILA_CHEIA,
        /** Would be enqueued, but {@code canEnqueue} was false (the requester used up their own quota). */
        SEM_COTA
    }

    record Input(long id, String resource, String externalId, int attempts) {}

    /**
     * Enqueues the request if it is not already queued and fewer than {@code maxPending} are waiting.
     * With {@code canEnqueue} false, a request that is already queued or failed recently gets the same answer,
     * and a new request gets {@code SEM_COTA} without being inserted.
     */
    QueueRequest ask(String resource, String externalId, int maxPending, boolean canEnqueue);

    /** Claims up to {@code limit} pending requests (marked {@code PROCESSANDO}) without racing other instances. */
    List<Input> reserve(int limit);

    void complete(long requestId, int loadId);

    void markFailed(long requestId, String error);

    /** Deletes requests completed or failed more than {@code days} ago; returns how many. */
    int deleteResolved(int days);
}
