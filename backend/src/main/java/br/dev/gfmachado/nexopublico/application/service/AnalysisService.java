package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.CalculateBottlenecksUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.CalculateFrontOverlapUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.GenerateProximityMapUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.AnalyzeOutliersUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.ListUnusualEntriesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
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

    private final GenerateProximityMapUsecase map;
    private final CalculateFrontOverlapUsecase overlap;
    private final CalculateBottlenecksUsecase bottlenecks;
    private final AnalyzeOutliersUsecase outliers;
    private final ListUnusualEntriesUsecase unusual;
    private final HeavyQueries heavy;

    public AnalysisService(GenerateProximityMapUsecase map, CalculateFrontOverlapUsecase overlap,
                           CalculateBottlenecksUsecase bottlenecks, AnalyzeOutliersUsecase outliers,
                           ListUnusualEntriesUsecase unusual, HeavyQueries heavy) {
        this.heavy = heavy;
        this.map = map;
        this.overlap = overlap;
        this.bottlenecks = bottlenecks;
        this.outliers = outliers;
        this.unusual = unusual;
    }

    /** Em cache no próprio caso de uso; a leitura do banco passa por {@link ValuesByCategory}. */
    public AnalysisQueries.OutlierLab outliers(int year, Integer category, OutlierDetection.Criterion criterion) {
        return outliers.execute(new AnalyzeOutliersUsecase.Input(year, category, criterion));
    }

    @Cacheable(value = "lancamentos-incomuns", sync = true)
    public Page<SpendingQueries.UnusualEntry> unusualEntries(ListUnusualEntriesUsecase.Input input) {
        return heavy.execute(() -> unusual.execute(input));
    }

    @Cacheable(value = "mapa-proximidade", sync = true)
    public AnalysisQueries.ProximityMap proximityMap(int term) {
        // B2: só a leitura da matriz roda na transação (libera a conexão); o cálculo pesado (MDS, k-medoides) vem fora.
        return heavy.execute(() -> map.load(term), data -> map.calculate(term, data));
    }

    @Cacheable(value = "sobreposicao-frentes", sync = true)
    public List<AnalysisQueries.Overlap> frontOverlap(int term, int minMembers, int limit) {
        // B2: lê as frentes na transação; os ~51 mil pares (Jaccard) são calculados fora dela.
        var input = new CalculateFrontOverlapUsecase.Input(term, minMembers, limit);
        return heavy.execute(() -> overlap.read(term), fronts -> overlap.calculate(input, fronts));
    }

    @Cacheable(value = "gargalos", sync = true)
    public List<AnalysisQueries.Bottleneck> bottlenecks(int year, List<String> kinds, int minPassages) {
        return heavy.execute(() -> bottlenecks.execute(new CalculateBottlenecksUsecase.Input(year, kinds, minPassages)));
    }
}
