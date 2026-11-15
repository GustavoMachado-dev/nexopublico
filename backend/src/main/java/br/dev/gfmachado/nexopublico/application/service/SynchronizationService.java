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
 * Fachada das cargas. Sem @Transactional aqui: cada caso de uso de carga define transações por etapa.
 * Uma carga por vez, para não haver duas gravando os mesmos dados. Ao terminar, limpa os caches de
 * leitura, que passariam a mostrar dados antigos.
 */
@Service
public class SynchronizationService {

    /** Caches que leem proposições, tramitações ou o registro das cargas: os afetados pela fila sob demanda. */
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

    /** Legislaturas, partidos, deputados, histórico, órgãos e frentes. Pré-requisito das cargas anuais. */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force) {
        return loadRegistries(term, force, r -> {});
    }

    /** Como {@link #loadRegistries(int, boolean)}, avisando {@code progress} a cada etapa (acompanhamento ao vivo). */
    public List<DataLoadResultDTO> loadRegistries(int term, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(() -> registrations.execute(new LoadReferenceDataUsecase.Input(term, force), progress));
    }

    /**
     * Proposições, eventos, votações e despesas do ano, e os resumos se algo mudou. Se alguma carga gravou dados,
     * regenera os arquivos do ano da base para download.
     */
    public List<DataLoadResultDTO> loadYear(int year, boolean force) {
        return loadYear(year, force, r -> {});
    }

    /** Como {@link #loadYear(int, boolean)}, avisando {@code progress} a cada etapa (acompanhamento ao vivo). */
    public List<DataLoadResultDTO> loadYear(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return exclusive(() -> {
            List<DataLoadResultDTO> results = this.year.execute(new LoadYearUsecase.Input(year, force), progress);
            if (results.stream().anyMatch(SynchronizationService::completed)) exports.generate(year, EnumSet.allOf(ExportDataset.class));
            return results;
        });
    }

    /** Só as proposições do ano (proposições, autores, temas, tramitações) e os resumos, se mudou. */
    public List<DataLoadResultDTO> loadProposals(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.PROPOSICOES, force, progress);
    }

    /** Só os eventos do ano (eventos, órgãos, presença) e os resumos, se mudou. */
    public List<DataLoadResultDTO> loadEvents(int year, boolean force, Consumer<DataLoadResultDTO> progress) {
        return loadGroup(year, LoadYearUsecase.Group.EVENTOS, force, progress);
    }

    /** Só as votações do ano (votações, votos, orientações, objetos, proposições) e os resumos, se mudou. */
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

    /** Regenera todos os arquivos do ano da base para download, sem carregar nada. */
    public List<DatasetExport> generateExports(int year) {
        return exclusive(() -> exports.generate(year, EnumSet.allOf(ExportDataset.class)));
    }

    /**
     * Gera de novo os arquivos da base registrados que faltam no disco. Na trava das cargas: com uma carga em
     * andamento, DataLoadInProgressException, e o agendamento tenta no ciclo seguinte.
     */
    public List<DatasetExport> repairExports() {
        return exclusive(exports::repair);
    }

    private static boolean completed(DataLoadResultDTO r) {
        return r.situation() == DataLoadResultDTO.Situation.CONCLUIDA;
    }

    /**
     * Processa um lote da fila sob demanda. Não usa a trava das cargas em massa: grava itens avulsos, que
     * não disputam com elas. Se algo foi gravado, limpa só os caches que leem o que a carga sob demanda grava
     * (proposição, autores, temas, tramitação e o registro da carga): os demais continuam válidos.
     */
    public int processQueue(int limit) {
        int finished = queue.execute(limit);
        if (finished > 0) clearCaches(QUEUE_CACHES);
        return finished;
    }

    /** Apaga os pedidos da fila resolvidos há mais de {@code dias}. */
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
