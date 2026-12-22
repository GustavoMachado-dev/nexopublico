package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.port.DataLoadMetricsPort;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadReferenceDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearExpensesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.CleanUpOnDemandQueueUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.FindMissingDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.ProcessOnDemandQueueUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.RecalculateYearSummariesUsecase;
import br.dev.gfmachado.nexopublico.core.port.EdgeCachePort;
import br.dev.gfmachado.nexopublico.core.rule.DataCoverage;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Coordinates bulk data loads and export generation. Each use case defines
 * the transactions for its steps. An instance-level lock protects bulk work
 * and the subsequent invalidation of read caches, which only happens when the
 * work wrote data (or failed midway). Every data load, whoever started it (the
 * schedules, the data repair or the admin queue), reports its duration, outcome
 * and rows to DataLoadMetricsPort.
 */
@Service
public class SynchronizationService {

    /** Read caches affected by changes to proposals, processing steps or the load log. */
    static final List<String> QUEUE_CACHES = List.of(
        "gargalos",
        "situacao-dados",
        "proposicoes-lista",
        "deputado-autorias"
    );

    private final LoadReferenceDataUsecase registrations;
    private final LoadYearUsecase year;
    private final LoadYearExpensesUsecase expenses;
    private final RecalculateYearSummariesUsecase summaries;
    private final ProcessOnDemandQueueUsecase queue;
    private final CleanUpOnDemandQueueUsecase clearQueue;
    private final FindMissingDataUsecase missing;
    private final DatasetExportService exports;
    private final CacheManager caches;
    private final EdgeCachePort edge;
    private final DataLoadMetricsPort metrics;
    private final ReentrantLock loading = new ReentrantLock();

    /** Receives the use cases, export service, cache manager, the edge cache and the data load metrics. */
    public SynchronizationService(
        LoadReferenceDataUsecase registrations,
        LoadYearUsecase year,
        LoadYearExpensesUsecase expenses,
        RecalculateYearSummariesUsecase summaries,
        ProcessOnDemandQueueUsecase queue,
        CleanUpOnDemandQueueUsecase clearQueue,
        FindMissingDataUsecase missing,
        DatasetExportService exports,
        CacheManager caches,
        EdgeCachePort edge,
        DataLoadMetricsPort metrics
    ) {
        this.exports = exports;
        this.queue = queue;
        this.clearQueue = clearQueue;
        this.missing = missing;
        this.registrations = registrations;
        this.year = year;
        this.expenses = expenses;
        this.summaries = summaries;
        this.caches = caches;
        this.edge = edge;
        this.metrics = metrics;
    }

    /**
     * Loads the terms, parties, deputies, history, bodies and fronts required
     * by the annual data loads.
     */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force) {
        return loadRegistries(term, force, r -> {});
    }

    /** Loads reference data and reports progress at each step. */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(
            () -> measured(
                DataLoadQueue.Kind.REFERENCE_DATA,
                () -> registrations.execute(
                    new LoadReferenceDataUsecase.Input(
                        term,
                        force
                    ),
                    progress
                )
            ),
            SynchronizationService::anyCompleted
        );
    }

    /**
     * Loads annual proposals, events, voting events and expenses. The use case
     * recalculates summaries if data changed. A completed step triggers exports.
     */
    public List<DataLoadResultDTO> loadYear(int year, boolean force) {
        return loadYear(year, force, r -> {});
    }

    /** Reports progress during the annual load and generates exports after a completed step. */
    public List<DataLoadResultDTO> loadYear(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(
            () -> {
                List<DataLoadResultDTO> results = measured(
                    DataLoadQueue.Kind.YEAR,
                    () -> this.year.execute(
                        new LoadYearUsecase.Input(
                            year,
                            force
                        ),
                        progress
                    )
                );
                generateExportsIfCompleted(year, results);
                return results;
            },
            SynchronizationService::anyCompleted
        );
    }

    /** Loads the year's proposals, authors, topics and processing steps, with summary updates if needed. */
    public List<DataLoadResultDTO> loadProposals(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.PROPOSALS, force, progress);
    }

    /** Loads the year's events, bodies and attendance, with summary updates if needed. */
    public List<DataLoadResultDTO> loadEvents(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.EVENTS, force, progress);
    }

    /** Loads the year's voting events, votes, guidance, objects and proposals, with summary updates if needed. */
    public List<DataLoadResultDTO> loadVotingEvents(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.VOTING_EVENTS, force, progress);
    }

    /** Runs the selected annual group and generates exports after a completed step. */
    private List<DataLoadResultDTO> loadGroup(
        int year,
        LoadYearUsecase.Group group,
        boolean force,
        Consumer<DataLoadResultDTO> progress
    ) {
        DataLoadQueue.Kind kind = switch (group) {
            case PROPOSALS -> DataLoadQueue.Kind.PROPOSALS;
            case EVENTS -> DataLoadQueue.Kind.EVENTS;
            case VOTING_EVENTS -> DataLoadQueue.Kind.VOTING_EVENTS;
        };

        return exclusive(
            () -> {
                List<DataLoadResultDTO> results = measured(
                    kind,
                    () -> this.year.executeGroup(
                        year,
                        group,
                        force,
                        progress
                    )
                );
                generateExportsIfCompleted(year, results);
                return results;
            },
            SynchronizationService::anyCompleted
        );
    }

    /** Rebuilds all exports for the year when at least one step reports completion. */
    private void generateExportsIfCompleted(int year, List<DataLoadResultDTO> results) {
        if (anyCompleted(results)) {
            exports.generate(
                year,
                EnumSet.allOf(ExportDataset.class)
            );
        }
    }

    /** Loads the year's expenses unless the file has not changed. */
    public DataLoadResultDTO loadExpenses(int year) {
        return loadExpenses(year, false);
    }

    /**
     * Loads the year's expenses and rebuilds expense and deputy metrics exports on completion.
     *
     * @param force reloads even if the file has not changed
     */
    public DataLoadResultDTO loadExpenses(int year, boolean force) {
        return exclusive(
            () -> {
                DataLoadResultDTO r = measuredStep(
                    DataLoadQueue.Kind.EXPENSES,
                    () -> expenses.execute(
                        new LoadYearExpensesUsecase.Input(
                            year,
                            force
                        )
                    )
                );
                if (completed(r)) {
                    exports.generate(
                        year,
                        EnumSet.of(
                            ExportDataset.EXPENSES,
                            ExportDataset.DEPUTY_METRICS
                        )
                    );
                }
                return r;
            },
            SynchronizationService::completed
        );
    }

    /** Recalculates the year's summaries and rebuilds the deputy metrics export on completion. */
    public DataLoadResultDTO recalculateSummaries(int year) {
        return exclusive(
            () -> {
                DataLoadResultDTO r = measuredStep(
                    DataLoadQueue.Kind.SUMMARIES,
                    () -> summaries.execute(year)
                );
                if (completed(r)) {
                    exports.generate(
                        year,
                        EnumSet.of(ExportDataset.DEPUTY_METRICS)
                    );
                }
                return r;
            },
            SynchronizationService::completed
        );
    }

    /** Regenerates all downloadable database files for the year from existing data. */
    public List<DatasetExport> generateExports(int year) {
        return exclusive(
            () -> exports.generate(
                year,
                EnumSet.allOf(ExportDataset.class)
            ),
            SynchronizationService::regenerated
        );
    }

    /**
     * Recreates registered export files that are missing from disk.
     * If the load lock is busy, the scheduler can retry on its next cycle.
     * When nothing was missing, the caches and the edge are left alone.
     */
    public List<DatasetExport> repairExports() {
        return exclusive(
            exports::repair,
            SynchronizationService::regenerated
        );
    }

    /**
     * Runs a data load of the kind and reports it to the metrics: its steps when it returns, the failure when it
     * throws (the exception goes on to the caller).
     */
    private List<DataLoadResultDTO> measured(DataLoadQueue.Kind kind, Supplier<List<DataLoadResultDTO>> load) {
        long start = System.nanoTime();

        try {
            List<DataLoadResultDTO> steps = load.get();
            Duration took = Duration.ofNanos(System.nanoTime() - start);
            metrics.loadFinished(kind, steps, took);
            return steps;
        } catch (RuntimeException e) {
            Duration took = Duration.ofNanos(System.nanoTime() - start);
            metrics.loadFailed(kind, took);
            throw e;
        }
    }

    /** Same as measured, for a data load made of a single step. */
    private DataLoadResultDTO measuredStep(DataLoadQueue.Kind kind, Supplier<DataLoadResultDTO> load) {
        return measured(kind, () -> List.of(load.get())).getFirst();
    }

    /** Checks whether a load result reports completion. */
    private static boolean completed(DataLoadResultDTO r) {
        return r.situation() == DataLoadResultDTO.Situation.COMPLETED;
    }

    /** Checks whether at least one step reports completion, that is, wrote new data. */
    private static boolean anyCompleted(List<DataLoadResultDTO> results) {
        return results.stream().anyMatch(SynchronizationService::completed);
    }

    /** Checks whether any export file was written. */
    private static boolean regenerated(List<DatasetExport> files) {
        return !files.isEmpty();
    }

    /**
     * Processes the on-demand queue independently of the bulk load lock.
     * When the queue writes data, invalidates the caches for those changes.
     */
    public int processQueue(int limit) {
        int finished = queue.execute(limit);
        if (finished > 0) {
            clearCaches(QUEUE_CACHES);
        }
        return finished;
    }

    /** Deletes queue requests resolved more than the given number of days ago. */
    public int clearQueue(int days) {
        return clearQueue.execute(days);
    }

    /**
     * Legislative terms and years the database should have and does not, newest first. Read without the load lock:
     * it only reads the data load record.
     */
    public DataCoverage.Gap missingData(LocalDate today) {
        return missing.execute(today);
    }

    /** Reports whether the bulk load lock is currently held. */
    public boolean inProgress() {
        return loading.isLocked();
    }

    /**
     * Runs a bulk load of a scheduled job once the load lock is free, waiting up to {@code timeout} for the load in
     * progress (a data repair can hold the lock for hours). The admin and HTTP paths do not wait: their loads throw
     * {@link DataLoadInProgressException} at once.
     *
     * @param load calls one of this service's bulk loads, which takes the lock again on the same thread (the lock
     *             is reentrant) and invalidates the caches as usual
     * @throws DataLoadInProgressException when the lock is still held after the timeout, or the wait is interrupted
     */
    public <T> T waitingForLock(Duration timeout, Supplier<T> load) {
        try {
            if (!loading.tryLock(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new DataLoadInProgressException();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataLoadInProgressException();
        }

        try {
            return load.get();
        } finally {
            loading.unlock();
        }
    }

    /**
     * Holds the load lock through cache invalidation and always releases it.
     * The read caches and the edge are invalidated only when {@code changed}
     * accepts the result, or when the load threw: it may have written part of
     * its data. A cache failure is suppressed when the load has already failed.
     *
     * @throws DataLoadInProgressException when another load holds the lock
     */
    private <T> T exclusive(Supplier<T> load, Predicate<? super T> changed) {
        if (!loading.tryLock()) {
            throw new DataLoadInProgressException();
        }

        Throwable loadFailure = null;
        boolean invalidate = true;

        try {
            T result = load.get();
            invalidate = changed.test(result);
            return result;
        } catch (RuntimeException | Error ex) {
            loadFailure = ex;
            throw ex;
        } finally {
            try {
                if (invalidate) {
                    clearCaches();
                }
            } catch (RuntimeException | Error cacheFailure) {
                if (loadFailure == null) {
                    throw cacheFailure;
                }
                if (loadFailure != cacheFailure) {
                    loadFailure.addSuppressed(cacheFailure);
                }
            } finally {
                loading.unlock();
            }
        }
    }

    /**
     * Invalidates the read caches registered with the cache manager and the pages kept at the edge (CDN). The
     * on-demand queue does not purge the edge: the site does not keep pages still waiting for the queue there.
     */
    private void clearCaches() {
        clearCaches(caches.getCacheNames());
        edge.purge();
    }

    /** Invalidates the named caches that are available. */
    private void clearCaches(Collection<String> names) {
        names.forEach(name -> {
            var cache = caches.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
    }

    /** Signals that the bulk load lock is already held by another thread. */
    public static class DataLoadInProgressException extends RuntimeException {

        /** Supplies the message shown when a new load cannot start. */
        public DataLoadInProgressException() {
            super("Já existe uma carga em andamento");
        }
    }
}
