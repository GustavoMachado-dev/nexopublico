package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadReferenceDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearExpensesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.CleanUpOnDemandQueueUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.ProcessOnDemandQueueUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.RecalculateYearSummariesUsecase;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Facade of the data loads. No @Transactional here: each data load use case defines transactions per step.
 * One data load at a time, so that two never write the same data. When finished, clears the read
 * caches, which would otherwise show stale data.
 */
@Service
public class SynchronizationService {

    /** Caches that read proposals, processing steps or the data load log: the ones affected by the on-demand queue. */
    static final List<String> QUEUE_CACHES = List.of("gargalos", "situacao-dados");

    private final LoadReferenceDataUsecase registrations;
    private final LoadYearUsecase year;
    private final LoadYearExpensesUsecase expenses;
    private final RecalculateYearSummariesUsecase summaries;
    private final ProcessOnDemandQueueUsecase queue;
    private final CleanUpOnDemandQueueUsecase clearQueue;
    private final DatasetExportService exports;
    private final CacheManager caches;
    private final ReentrantLock loading = new ReentrantLock();

    public SynchronizationService(LoadReferenceDataUsecase registrations, LoadYearUsecase year,
                                LoadYearExpensesUsecase expenses, RecalculateYearSummariesUsecase summaries,
                                ProcessOnDemandQueueUsecase queue, CleanUpOnDemandQueueUsecase clearQueue,
                                DatasetExportService exports, CacheManager caches) {
        this.exports = exports;
        this.queue = queue;
        this.clearQueue = clearQueue;
        this.registrations = registrations;
        this.year = year;
        this.expenses = expenses;
        this.summaries = summaries;
        this.caches = caches;
    }

    /** Legislative terms, parties, deputies, history, bodies and fronts. Prerequisite of the annual data loads. */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force) {
        return loadRegistries(term, force, r -> {});
    }

    /** Like {@link #loadRegistries(int, boolean)}, notifying {@code progress} at each step (live tracking). */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(() -> registrations.execute(new LoadReferenceDataUsecase.Input(term, force), progress));
    }

    /**
     * Proposals, events, voting events and expenses of the year, and the summaries if anything changed. If any data
     * load wrote data, regenerates the year's files of the downloadable database.
     */
    public List<DataLoadResultDTO> loadYear(int year, boolean force) {
        return loadYear(year, force, r -> {});
    }

    /** Like {@link #loadYear(int, boolean)}, notifying {@code progress} at each step (live tracking). */
    public List<DataLoadResultDTO> loadYear(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(() -> {
            List<DataLoadResultDTO> results = this.year.execute(new LoadYearUsecase.Input(year, force), progress);
            if (results.stream().anyMatch(SynchronizationService::completed)) exports.generate(year, EnumSet.allOf(ExportDataset.class));
            return results;
        });
    }

    /** Only the year's proposals (proposals, authors, topics, processing steps) and the summaries, if changed. */
    public List<DataLoadResultDTO> loadProposals(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.PROPOSICOES, force, progress);
    }

    /** Only the year's events (events, bodies, attendance) and the summaries, if changed. */
    public List<DataLoadResultDTO> loadEvents(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.EVENTOS, force, progress);
    }

    /** Only the year's voting events (votes, guidance, objects, proposals) and the summaries, if changed. */
    public List<DataLoadResultDTO> loadVotingEvents(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.VOTACOES, force, progress);
    }

    private List<DataLoadResultDTO> loadGroup(int year, LoadYearUsecase.Group group, boolean force,
                                                  Consumer<DataLoadResultDTO> progress) {
        return exclusive(() -> {
            List<DataLoadResultDTO> results = this.year.executeGroup(year, group, force, progress);
            if (results.stream().anyMatch(SynchronizationService::completed)) exports.generate(year, EnumSet.allOf(ExportDataset.class));
            return results;
        });
    }

    public DataLoadResultDTO loadExpenses(int year) {
        return exclusive(() -> {
            DataLoadResultDTO r = expenses.execute(year);
            if (completed(r)) exports.generate(year, EnumSet.of(ExportDataset.DESPESAS, ExportDataset.METRICAS_DEPUTADOS));
            return r;
        });
    }

    public DataLoadResultDTO recalculateSummaries(int year) {
        return exclusive(() -> {
            DataLoadResultDTO r = summaries.execute(year);
            if (completed(r)) exports.generate(year, EnumSet.of(ExportDataset.METRICAS_DEPUTADOS));
            return r;
        });
    }

    /** Regenerates all the year's files of the downloadable database, without loading anything. */
    public List<DatasetExport> generateExports(int year) {
        return exclusive(() -> exports.generate(year, EnumSet.allOf(ExportDataset.class)));
    }

    /**
     * Regenerates the registered database files that are missing from disk. Under the data load lock: with a data
     * load in progress, DataLoadInProgressException, and the scheduler retries on the next cycle.
     */
    public List<DatasetExport> repairExports() {
        return exclusive(exports::repair);
    }

    private static boolean completed(DataLoadResultDTO r) {
        return r.situation() == DataLoadResultDTO.Situation.CONCLUIDA;
    }

    /**
     * Processes a batch of the on-demand queue. Does not use the bulk data load lock: it writes individual items,
     * which do not compete with them. If anything was written, clears only the caches that read what the on-demand
     * load writes (proposal, authors, topics, processing steps and the data load log): the others remain valid.
     */
    public int processQueue(int limit) {
        int finished = queue.execute(limit);
        if (finished > 0) clearCaches(QUEUE_CACHES);
        return finished;
    }

    /** Deletes the queue requests resolved more than {@code days} ago. */
    public int clearQueue(int days) {
        return clearQueue.execute(days);
    }

    public boolean inProgress() {
        return loading.isLocked();
    }

    private <T> T exclusive(Supplier<T> load) {
        if (!loading.tryLock()) throw new DataLoadInProgressException();
        try {
            return load.get();
        } finally {
            clearCaches();
            loading.unlock();
        }
    }

    private void clearCaches() {
        clearCaches(caches.getCacheNames());
    }

    private void clearCaches(Collection<String> names) {
        names.forEach(name -> {
            var cache = caches.getCache(name);
            if (cache != null) cache.clear();
        });
    }

    public static class DataLoadInProgressException extends RuntimeException {
        public DataLoadInProgressException() {
            super("Já existe uma carga em andamento");
        }
    }
}
