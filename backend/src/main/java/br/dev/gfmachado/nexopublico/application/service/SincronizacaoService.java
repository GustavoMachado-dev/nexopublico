package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.CarregarAnoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.CarregarCadastrosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.CarregarDespesasAnoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.LimparFilaSobDemandaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.ProcessarFilaSobDemandaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.RecalcularResumosAnoUsecase;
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
public class SincronizacaoService {

    /** Caches que leem proposições, tramitações ou o registro das cargas: os afetados pela fila sob demanda. */
    static final List<String> CACHES_DA_FILA = List.of("gargalos", "situacao-dados");

    private final CarregarCadastrosUsecase cadastros;
    private final CarregarAnoUsecase ano;
    private final CarregarDespesasAnoUsecase despesas;
    private final RecalcularResumosAnoUsecase resumos;
    private final ProcessarFilaSobDemandaUsecase fila;
    private final LimparFilaSobDemandaUsecase limparFila;
    private final ExportacaoService exportacoes;
    private final CacheManager caches;
    private final ReentrantLock emCarga = new ReentrantLock();

    public SincronizacaoService(CarregarCadastrosUsecase cadastros, CarregarAnoUsecase ano,
                                CarregarDespesasAnoUsecase despesas, RecalcularResumosAnoUsecase resumos,
                                ProcessarFilaSobDemandaUsecase fila, LimparFilaSobDemandaUsecase limparFila,
                                ExportacaoService exportacoes, CacheManager caches) {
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
    public List<ResultadoCargaDTO> carregarCadastros(int legislatura, boolean forcar) {
        return carregarCadastros(legislatura, forcar, r -> {});
    }

    /** Como {@link #carregarCadastros(int, boolean)}, avisando {@code progresso} a cada etapa (acompanhamento ao vivo). */
    public List<ResultadoCargaDTO> carregarCadastros(int legislatura, boolean forcar, Consumer<ResultadoCargaDTO> progresso) {
        return exclusivo(() -> cadastros.executar(new CarregarCadastrosUsecase.Pedido(legislatura, forcar), progresso));
    }

    /**
     * Proposições, eventos, votações e despesas do ano, e os resumos se algo mudou. Se alguma carga gravou dados,
     * regenera os arquivos do ano da base para download.
     */
    public List<ResultadoCargaDTO> carregarAno(int ano, boolean forcar) {
        return carregarAno(ano, forcar, r -> {});
    }

    /** Como {@link #carregarAno(int, boolean)}, avisando {@code progresso} a cada etapa (acompanhamento ao vivo). */
    public List<ResultadoCargaDTO> carregarAno(int ano, boolean forcar, Consumer<ResultadoCargaDTO> progresso) {
        return exclusivo(() -> {
            List<ResultadoCargaDTO> resultados = this.ano.executar(new CarregarAnoUsecase.Pedido(ano, forcar), progresso);
            if (resultados.stream().anyMatch(SincronizacaoService::concluida)) exportacoes.gerar(ano, EnumSet.allOf(ConjuntoExportacao.class));
            return resultados;
        });
    }

    /** Só as proposições do ano (proposições, autores, temas, tramitações) e os resumos, se mudou. */
    public List<ResultadoCargaDTO> carregarProposicoes(int ano, boolean forcar, Consumer<ResultadoCargaDTO> progresso) {
        return carregarGrupo(ano, CarregarAnoUsecase.Grupo.PROPOSICOES, forcar, progresso);
    }

    /** Só os eventos do ano (eventos, órgãos, presença) e os resumos, se mudou. */
    public List<ResultadoCargaDTO> carregarEventos(int ano, boolean forcar, Consumer<ResultadoCargaDTO> progresso) {
        return carregarGrupo(ano, CarregarAnoUsecase.Grupo.EVENTOS, forcar, progresso);
    }

    /** Só as votações do ano (votações, votos, orientações, objetos, proposições) e os resumos, se mudou. */
    public List<ResultadoCargaDTO> carregarVotacoes(int ano, boolean forcar, Consumer<ResultadoCargaDTO> progresso) {
        return carregarGrupo(ano, CarregarAnoUsecase.Grupo.VOTACOES, forcar, progresso);
    }

    private List<ResultadoCargaDTO> carregarGrupo(int ano, CarregarAnoUsecase.Grupo grupo, boolean forcar,
                                                  Consumer<ResultadoCargaDTO> progresso) {
        return exclusivo(() -> {
            List<ResultadoCargaDTO> resultados = this.ano.executarGrupo(ano, grupo, forcar, progresso);
            if (resultados.stream().anyMatch(SincronizacaoService::concluida)) exportacoes.gerar(ano, EnumSet.allOf(ConjuntoExportacao.class));
            return resultados;
        });
    }

    public ResultadoCargaDTO carregarDespesas(int ano) {
        return exclusivo(() -> {
            ResultadoCargaDTO r = despesas.executar(ano);
            if (concluida(r)) exportacoes.gerar(ano, EnumSet.of(ConjuntoExportacao.DESPESAS, ConjuntoExportacao.METRICAS_DEPUTADOS));
            return r;
        });
    }

    public ResultadoCargaDTO recalcularResumos(int ano) {
        return exclusivo(() -> {
            ResultadoCargaDTO r = resumos.executar(ano);
            if (concluida(r)) exportacoes.gerar(ano, EnumSet.of(ConjuntoExportacao.METRICAS_DEPUTADOS));
            return r;
        });
    }

    /** Regenera todos os arquivos do ano da base para download, sem carregar nada. */
    public List<Exportacao> gerarExportacoes(int ano) {
        return exclusivo(() -> exportacoes.gerar(ano, EnumSet.allOf(ConjuntoExportacao.class)));
    }

    /**
     * Gera de novo os arquivos da base registrados que faltam no disco. Na trava das cargas: com uma carga em
     * andamento, CargaEmAndamentoException, e o agendamento tenta no ciclo seguinte.
     */
    public List<Exportacao> repararExportacoes() {
        return exclusivo(exportacoes::reparar);
    }

    private static boolean concluida(ResultadoCargaDTO r) {
        return r.situacao() == ResultadoCargaDTO.Situacao.CONCLUIDA;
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
        if (!emCarga.tryLock()) throw new CargaEmAndamentoException();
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

    public static class CargaEmAndamentoException extends RuntimeException {
        public CargaEmAndamentoException() {
            super("Já existe uma carga em andamento");
        }
    }
}
