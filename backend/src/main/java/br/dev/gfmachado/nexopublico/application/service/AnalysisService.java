package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalculateBottlenecksUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalculateFrontOverlapUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.GenerateProximityMapUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.AnalyzeOutliersUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.ListUnusualEntriesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Análises numéricas: caras de calcular e estáveis entre cargas, por isso em cache. Cada cálculo novo passa por
 * {@link HeavyQueries}, que limita quantos rodam ao mesmo tempo e abre a transação (30 s). Uma resposta em
 * cache não abre transação. sync = true: pedidos iguais simultâneos esperam um único cálculo.
 */
@Service
public class AnalysisService {

    private final GenerateProximityMapUsecase mapa;
    private final CalculateFrontOverlapUsecase sobreposicao;
    private final CalculateBottlenecksUsecase gargalos;
    private final AnalyzeOutliersUsecase outliers;
    private final ListUnusualEntriesUsecase incomuns;
    private final HeavyQueries pesadas;

    public AnalysisService(GenerateProximityMapUsecase mapa, CalculateFrontOverlapUsecase sobreposicao,
                           CalculateBottlenecksUsecase gargalos, AnalyzeOutliersUsecase outliers,
                           ListUnusualEntriesUsecase incomuns, HeavyQueries pesadas) {
        this.pesadas = pesadas;
        this.mapa = mapa;
        this.sobreposicao = sobreposicao;
        this.gargalos = gargalos;
        this.outliers = outliers;
        this.incomuns = incomuns;
    }

    /** Em cache no próprio caso de uso; a leitura do banco passa por {@link ValuesByCategory}. */
    public AnalysisQueries.OutlierLab outliers(int ano, Integer categoria, OutlierDetection.Criterion criterio) {
        return outliers.executar(new AnalyzeOutliersUsecase.Input(ano, categoria, criterio));
    }

    @Cacheable(value = "lancamentos-incomuns", sync = true)
    public Page<SpendingQueries.UnusualEntry> lancamentosIncomuns(ListUnusualEntriesUsecase.Input pedido) {
        return pesadas.executar(() -> incomuns.executar(pedido));
    }

    @Cacheable(value = "mapa-proximidade", sync = true)
    public AnalysisQueries.ProximityMap mapaProximidade(int legislatura) {
        // B2: só a leitura da matriz roda na transação (libera a conexão); o cálculo pesado (MDS, k-medoides) vem fora.
        return pesadas.executar(() -> mapa.carregar(legislatura), dados -> mapa.calcular(legislatura, dados));
    }

    @Cacheable(value = "sobreposicao-frentes", sync = true)
    public List<AnalysisQueries.Overlap> sobreposicaoFrentes(int legislatura, int minimoMembros, int limite) {
        // B2: lê as frentes na transação; os ~51 mil pares (Jaccard) são calculados fora dela.
        var pedido = new CalculateFrontOverlapUsecase.Input(legislatura, minimoMembros, limite);
        return pesadas.executar(() -> sobreposicao.ler(legislatura), frentes -> sobreposicao.calcular(pedido, frentes));
    }

    @Cacheable(value = "gargalos", sync = true)
    public List<AnalysisQueries.Bottleneck> gargalos(int ano, List<String> tipos, int minimoPassagens) {
        return pesadas.executar(() -> gargalos.executar(new CalculateBottlenecksUsecase.Input(ano, tipos, minimoPassagens)));
    }
}
