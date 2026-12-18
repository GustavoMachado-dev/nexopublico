package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts page views and visits per day in memory. A scheduled flush adds them to {@code leitura.visitas_dia} in
 * one write per day. Without it, every page view would update the same row of the day, and concurrent requests
 * would wait in line for that row's lock.
 *
 * Reading the counts flushes first (VisitsService), and a normal shutdown writes what is pending. Counts not yet
 * written are lost only if the process stops abruptly. Scheduling is enabled here because the flush must run even
 * with the scheduled loads and the accounts turned off.
 *
 * Thread safety: each day's total is merged and removed atomically; flushes run one at a time, so a reading that
 * flushes first waits for a flush already in progress. That reading calls the flush before opening its
 * transaction: while it waits, it holds no connection of the pool.
 */
@Component
@EnableScheduling
public class VisitCounter {

    private static final Logger log = LoggerFactory.getLogger(VisitCounter.class);

    /** Page views and visits of a day not yet written. */
    private record Totals(
        long visits,
        long pages
    ) {

        /** Sum of two partial totals of the same day. */
        Totals plus(Totals other) {
            return new Totals(visits + other.visits, pages + other.pages);
        }
    }

    /** Store that receives the batches. */
    private final VisitPort port;

    /** Pending totals per day (Brasília time). */
    private final ConcurrentHashMap<LocalDate, Totals> accumulated = new ConcurrentHashMap<>();

    /** Uses the supplied port to persist the counts. */
    public VisitCounter(VisitPort port) {
        this.port = port;
    }

    /** Records one page view of the day in memory and, when {@code newVisit}, one visit. */
    public void register(LocalDate day, boolean newVisit) {
        Totals one = new Totals(newVisit ? 1 : 0, 1);
        accumulated.merge(day, one, Totals::plus);
    }

    /** Persists the pending counts in a batch and requeues them after a failed write. */
    @Scheduled(
        fixedDelayString = "${nexopublico.visitas.flush-intervalo:15s}",
        initialDelayString = "15s"
    )
    public synchronized void flush() {
        if (accumulated.isEmpty()) {
            return;
        }

        List<VisitPort.Increment> batch = drainBatch();
        if (batch.isEmpty()) {
            return;
        }

        try {
            port.accumulate(batch);
        } catch (RuntimeException ex) {
            restoreBatch(batch);
            log.warn(
                "Could not write visit counts now ({} days returned): {}",
                batch.size(),
                ex.toString()
            );
        }
    }

    /** Writes what is pending before the application stops. */
    @PreDestroy
    public void flushOnShutdown() {
        flush();
    }

    /** Removes each day's total atomically. A merge after the removal starts a new total for a later flush. */
    private List<VisitPort.Increment> drainBatch() {
        List<VisitPort.Increment> batch = new ArrayList<>();
        for (LocalDate day : accumulated.keySet()) {
            Totals totals = accumulated.remove(day);
            if (totals != null) {
                batch.add(
                    new VisitPort.Increment(
                        day,
                        totals.visits(),
                        totals.pages()
                    )
                );
            }
        }
        return batch;
    }

    /** Merges the failed batch with any counts registered since the drain. */
    private void restoreBatch(List<VisitPort.Increment> batch) {
        for (VisitPort.Increment i : batch) {
            Totals totals = new Totals(i.visits(), i.pages());
            accumulated.merge(i.day(), totals, Totals::plus);
        }
    }
}
