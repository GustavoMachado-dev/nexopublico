package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Limit on heavy queries (analyses) running at the same time. Without it, a few requests with
 * different parameters, missing the cache, would take all the pool's connections for up to 30 s,
 * and the rest of the site would have no database.
 *
 * The slot is acquired before the transaction opens: whoever waits does not hold a connection.
 * With no slot within {@code waitTime}, the response is 503 (ServiceBusyException). Callers are
 * cached (@Cacheable), so only new calculations go through here; already calculated responses
 * neither wait for a slot nor use the database.
 *
 * Reentrant: a heavy query that calls another (unusual entries → lab → year values) uses the slot
 * it already has. Asking for a second slot would deadlock when all slots were held by queries of
 * this kind.
 */
@Component
public class HeavyQueries {

    /** Slots of the heavy queries, handed out in arrival order. */
    private final Semaphore slots;

    /** Longest wait for a slot, in milliseconds. */
    private final long waitMillis;

    /** Read-only transaction of up to 30 s around the database part. */
    private final TransactionTemplate tx;

    /** Whether the current thread already holds a slot, for reentrant calls. */
    private final ThreadLocal<Boolean> withSlot = ThreadLocal.withInitial(() -> false);

    /**
     * Reads the limits from the settings and prepares the read-only transaction.
     *
     * @param concurrent heavy queries that can run at the same time
     * @param waitTime longest wait for a slot before the 503
     */
    public HeavyQueries(
        @Value("${nexopublico.pesadas.simultaneas:2}") int concurrent,
        @Value("${nexopublico.pesadas.espera:2s}") Duration waitTime,
        PlatformTransactionManager transactions
    ) {
        this.slots = new Semaphore(concurrent, true);
        this.waitMillis = waitTime.toMillis();
        this.tx = new TransactionTemplate(transactions);
        this.tx.setReadOnly(true);
        this.tx.setTimeout(30);
    }

    /**
     * Runs the query in the read-only transaction while holding a slot. Within another heavy query
     * it reuses the slot and the transaction already open.
     *
     * @throws ServiceBusyException (503) when no slot frees up within the wait time
     */
    public <T> T execute(Supplier<T> query) {
        if (withSlot.get()) {
            return query.get();
        }

        try {
            if (!slots.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) {
                throw new ServiceBusyException();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException();
        }

        withSlot.set(true);

        try {
            return tx.execute(status -> query.get());
        } finally {
            withSlot.remove();
            slots.release();
        }
    }

    /**
     * For analyses with heavy CPU calculation: only the database {@code reading} runs in the
     * transaction (the connection returns to the pool as soon as it ends); the {@code calculation}
     * runs afterwards, outside the transaction, still holding the slot — so an analysis does not
     * hold an idle connection during processing. Reentrant like {@link #execute(Supplier)}: when
     * called from within another heavy query it reuses the slot and the transaction already open.
     *
     * @throws ServiceBusyException (503) when no slot frees up within the wait time
     */
    public <D, R> R execute(Supplier<D> reading, Function<D, R> calculation) {
        if (withSlot.get()) {
            return calculation.apply(reading.get());
        }

        try {
            if (!slots.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) {
                throw new ServiceBusyException();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException();
        }

        withSlot.set(true);

        try {
            D data = tx.execute(status -> reading.get());
            return calculation.apply(data);
        } finally {
            withSlot.remove();
            slots.release();
        }
    }

    /** Free slots right now (for tests and diagnostics). */
    int free() {
        return slots.availablePermits();
    }
}
