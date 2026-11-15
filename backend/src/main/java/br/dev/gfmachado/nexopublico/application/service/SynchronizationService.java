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
    static final List<String> CACHES_DA_FILA = List.of("gargalos", "situacao-dados");

    private final LoadReferenceDataUsecase cadastros;
    private final LoadYearUsecase ano;
    private final LoadYearExpensesUsecase despesas;
    private final RecalculateYearSummariesUsecase resumos;
    private final ProcessOnDemandQueueUsecase fila;
    private final CleanUpOnDemandQueueUsecase limparFila;
    private final DatasetExportService exportacoes;
    private final CacheManager caches;
    private final ReentrantLock emCarga = new ReentrantLock();

    public SynchronizationService(LoadReferenceDataUsecase cadastros, LoadYearUsecase ano,
                                LoadYearExpensesUsecase despesas, RecalculateYearSummariesUsecase resumos,
                                ProcessOnDemandQueueUsecase fila, CleanUpOnDemandQueueUsecase limparFila,
                                DatasetExportService exportacoes, CacheManager caches) {
        this.exportacoes = exportacoes;
        this.fila = fila;
        this.limparFila = limparFila;
        this.cadastros = cadastros;
        this.ano = ano;
        this.despesas = despesas;
        this.resumos = resumos;
        this.caches = caches;
    }

    /** Legislaturas, partidos, deputados, histórico, órgãos e frentes. Pré-requisito das cargas anuais. */
    public List<DataLoadResultDTO> carregarCadastros(int legislatura, boolean forcar) {
        return carregarCadastros(legislatura, forcar, r -> {});
    }

    /** Como {@link #carregarCadastros(int, boolean)}, avisando {@code progresso} a cada etapa (acompanhamento ao vivo). */
    public List<DataLoadResultDTO> carregarCadastros(int legislatura, boolean forcar, Consumer<DataLoadResultDTO> progresso) {
        return exclusivo(() -> cadastros.executar(new LoadReferenceDataUsecase.Input(legislatura, forcar), progresso));
    }

    /**
     * Proposições, eventos, votações e despesas do ano, e os resumos se algo mudou. Se alguma carga gravou dados,
     * regenera os arquivos do ano da base para download.
     */
    public List<DataLoadResultDTO> carregarAno(int ano, boolean forcar) {
        return carregarAno(ano, forcar, r -> {});
    }

    /** Como {@link #carregarAno(int, boolean)}, avisando {@code progresso} a cada etapa (acompanhamento ao vivo). */
    public List<DataLoadResultDTO> carregarAno(int ano, boolean forcar, Consumer<DataLoadResultDTO> progresso) {
        return exclusivo(() -> {
            List<DataLoadResultDTO> resultados = this.ano.executar(new LoadYearUsecase.Input(ano, forcar), progresso);
            if (resultados.stream().anyMatch(SynchronizationService::concluida)) exportacoes.gerar(ano, EnumSet.allOf(ExportDataset.class));
            return resultados;
        });
    }

    /** Só as proposições do ano (proposições, autores, temas, tramitações) e os resumos, se mudou. */
    public List<DataLoadResultDTO> carregarProposicoes(int ano, boolean forcar, Consumer<DataLoadResultDTO> progresso) {
        return carregarGrupo(ano, LoadYearUsecase.Group.PROPOSICOES, forcar, progresso);
    }

    /** Só os eventos do ano (eventos, órgãos, presença) e os resumos, se mudou. */
    public List<DataLoadResultDTO> carregarEventos(int ano, boolean forcar, Consumer<DataLoadResultDTO> progresso) {
        return carregarGrupo(ano, LoadYearUsecase.Group.EVENTOS, forcar, progresso);
    }

    /** Só as votações do ano (votações, votos, orientações, objetos, proposições) e os resumos, se mudou. */
    public List<DataLoadResultDTO> carregarVotacoes(int ano, boolean forcar, Consumer<DataLoadResultDTO> progresso) {
        return carregarGrupo(ano, LoadYearUsecase.Group.VOTACOES, forcar, progresso);
    }

    private List<DataLoadResultDTO> carregarGrupo(int ano, LoadYearUsecase.Group grupo, boolean forcar,
                                                  Consumer<DataLoadResultDTO> progresso) {
        return exclusivo(() -> {
            List<DataLoadResultDTO> resultados = this.ano.executarGrupo(ano, grupo, forcar, progresso);
            if (resultados.stream().anyMatch(SynchronizationService::concluida)) exportacoes.gerar(ano, EnumSet.allOf(ExportDataset.class));
            return resultados;
        });
    }

    public DataLoadResultDTO carregarDespesas(int ano) {
        return exclusivo(() -> {
            DataLoadResultDTO r = despesas.executar(ano);
            if (concluida(r)) exportacoes.gerar(ano, EnumSet.of(ExportDataset.DESPESAS, ExportDataset.METRICAS_DEPUTADOS));
            return r;
        });
    }

    public DataLoadResultDTO recalcularResumos(int ano) {
        return exclusivo(() -> {
            DataLoadResultDTO r = resumos.executar(ano);
            if (concluida(r)) exportacoes.gerar(ano, EnumSet.of(ExportDataset.METRICAS_DEPUTADOS));
            return r;
        });
    }

    /** Regenera todos os arquivos do ano da base para download, sem carregar nada. */
    public List<DatasetExport> gerarExportacoes(int ano) {
        return exclusivo(() -> exportacoes.gerar(ano, EnumSet.allOf(ExportDataset.class)));
    }

    /**
     * Gera de novo os arquivos da base registrados que faltam no disco. Na trava das cargas: com uma carga em
     * andamento, DataLoadInProgressException, e o agendamento tenta no ciclo seguinte.
     */
    public List<DatasetExport> repararExportacoes() {
        return exclusivo(exportacoes::reparar);
    }

    private static boolean concluida(DataLoadResultDTO r) {
        return r.situacao() == DataLoadResultDTO.Situation.CONCLUIDA;
    }

    /**
     * Processa um lote da fila sob demanda. Não usa a trava das cargas em massa: grava itens avulsos, que
     * não disputam com elas. Se algo foi gravado, limpa só os caches que leem o que a carga sob demanda grava
     * (proposição, autores, temas, tramitação e o registro da carga): os demais continuam válidos.
     */
    public int processarFila(int limite) {
        int concluidos = fila.executar(limite);
        if (concluidos > 0) limparCaches(CACHES_DA_FILA);
        return concluidos;
    }

    /** Apaga os pedidos da fila resolvidos há mais de {@code dias}. */
    public int limparFila(int dias) {
        return limparFila.executar(dias);
    }

    public boolean emAndamento() {
        return emCarga.isLocked();
    }

    private <T> T exclusivo(Supplier<T> carga) {
        if (!emCarga.tryLock()) throw new DataLoadInProgressException();
        try {
            return carga.get();
        } finally {
            limparCaches();
            emCarga.unlock();
        }
    }

    private void limparCaches() {
        limparCaches(caches.getCacheNames());
    }

    private void limparCaches(Collection<String> nomes) {
        nomes.forEach(nome -> {
            var cache = caches.getCache(nome);
            if (cache != null) cache.clear();
        });
    }

    public static class DataLoadInProgressException extends RuntimeException {
        public DataLoadInProgressException() {
            super("Já existe uma carga em andamento");
        }
    }
}
