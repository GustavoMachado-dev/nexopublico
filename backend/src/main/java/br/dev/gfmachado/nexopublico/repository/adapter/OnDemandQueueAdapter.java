package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Each operation in its own transaction: the queue is written from read-only requests. */
@Component
public class OnDemandQueueAdapter implements OnDemandQueuePort {

    /** Longest error message stored for a failed request. */
    private static final int MAX_ERROR_SIZE = 2000;

    private final JdbcClient jdbc;

    /** Uses the JDBC client to read and write the queue. */
    public OnDemandQueueAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Enqueues a request unless it failed in the last 24 hours, is already queued, the client has no
     * quota left or the queue is full.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public QueueRequest ask(String resource, String externalId, int maxPending, boolean canEnqueue) {
        boolean failedRecently = jdbc.sql("""
                    SELECT EXISTS (SELECT 1 FROM controle.fila_sob_demanda
                                    WHERE recurso = :r AND id_externo = :id AND status = 'FALHOU'
                                      AND processado_em > now() - interval '24 hours')
                """)
                .param("r", resource)
                .param("id", externalId)
                .query(Boolean.class)
        .single();

        if (failedRecently) {
            return QueueRequest.FAILED_RECENTLY;
        }

        boolean queued = jdbc.sql("""
                    SELECT EXISTS (SELECT 1 FROM controle.fila_sob_demanda
                                    WHERE recurso = :r AND id_externo = :id AND status IN ('PENDENTE', 'PROCESSANDO'))
                """)
                .param("r", resource)
                .param("id", externalId)
                .query(Boolean.class)
        .single();

        if (queued) {
            return QueueRequest.ALREADY_QUEUED;
        }

        if (!canEnqueue) {
            return QueueRequest.NO_QUOTA;
        }

        // The cap is checked in the INSERT itself; two concurrent requests may exceed it by one, which
        // does not matter.
        int inserted = jdbc.sql("""
                    INSERT INTO controle.fila_sob_demanda (recurso, id_externo)
                    SELECT :r, :id
                     WHERE (SELECT count(*) FROM controle.fila_sob_demanda WHERE status = 'PENDENTE') < :maximo
                    ON CONFLICT (recurso, id_externo) WHERE status IN ('PENDENTE', 'PROCESSANDO') DO NOTHING
                """)
                .param("r", resource)
                .param("id", externalId)
                .param("maximo", maxPending)
        .update();

        return inserted == 1 ? QueueRequest.QUEUED : QueueRequest.QUEUE_FULL;
    }

    /** Reserves up to {@code limit} pending requests, the oldest first, and marks them as processing. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<Input> reserve(int limit) {
        return jdbc.sql("""
                    UPDATE controle.fila_sob_demanda f SET status = 'PROCESSANDO', tentativas = f.tentativas + 1
                     WHERE f.id IN (SELECT id FROM controle.fila_sob_demanda WHERE status = 'PENDENTE'
                                     ORDER BY solicitado_em LIMIT :limite FOR UPDATE SKIP LOCKED)
                    RETURNING f.id, f.recurso, f.id_externo, f.tentativas
                """)
                .param("limite", limit)
                .query(
                    (rs, i) -> new Input(
                        rs.getLong(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getInt(4)
                    )
                )
        .list();
    }

    /** Marks the request as completed by the data load. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(long requestId, int loadId) {
        jdbc.sql("""
                    UPDATE controle.fila_sob_demanda SET status = 'CONCLUIDO', processado_em = now(), carga_id = :carga
                     WHERE id = :id
                """)
                .param("id", requestId)
                .param("carga", loadId)
        .update();
    }

    /** Marks the request as failed, keeping up to {@value #MAX_ERROR_SIZE} characters of the error. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(long requestId, String error) {
        jdbc.sql("""
                    UPDATE controle.fila_sob_demanda SET status = 'FALHOU', processado_em = now(), erro = :erro
                     WHERE id = :id
                """)
                .param("id", requestId)
                .param("erro", error == null ? null : error.substring(0, Math.min(error.length(), MAX_ERROR_SIZE)))
        .update();
    }

    /** Deletes the requests completed or failed more than {@code days} days ago; returns how many. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int deleteResolved(int days) {
        return jdbc.sql("""
                    DELETE FROM controle.fila_sob_demanda
                     WHERE status IN ('CONCLUIDO', 'FALHOU') AND processado_em < now() - make_interval(days => :dias)
                """)
                .param("dias", days)
        .update();
    }
}
