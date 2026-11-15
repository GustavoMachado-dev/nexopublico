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
    public AnalysisQueries.OutlierLab outliers(int ano, Integer categoria, OutlierDetection.Criterion criterio) {
        return outliers.execute(new AnalyzeOutliersUsecase.Input(ano, categoria, criterio));
    }

    @Cacheable(value = "lancamentos-incomuns", sync = true)
    public Page<SpendingQueries.UnusualEntry> unusualEntries(ListUnusualEntriesUsecase.Input pedido) {
        return heavy.execute(() -> unusual.execute(pedido));
    }

    @Cacheable(value = "mapa-proximidade", sync = true)
    public AnalysisQueries.ProximityMap proximityMap(int legislatura) {
        // B2: só a leitura da matriz roda na transação (libera a conexão); o cálculo pesado (MDS, k-medoides) vem fora.
        return heavy.execute(() -> map.load(legislatura), dados -> map.calculate(legislatura, dados));
    }

    @Cacheable(value = "sobreposicao-frentes", sync = true)
    public List<AnalysisQueries.Overlap> frontOverlap(int legislatura, int minimoMembros, int limite) {
        // B2: lê as frentes na transação; os ~51 mil pares (Jaccard) são calculados fora dela.
        var pedido = new CalculateFrontOverlapUsecase.Input(legislatura, minimoMembros, limite);
        return heavy.execute(() -> overlap.read(legislatura), frentes -> overlap.calculate(pedido, frentes));
    }

    @Cacheable(value = "gargalos", sync = true)
    public List<AnalysisQueries.Bottleneck> bottlenecks(int ano, List<String> tipos, int minimoPassagens) {
        return heavy.execute(() -> bottlenecks.execute(new CalculateBottlenecksUsecase.Input(ano, tipos, minimoPassagens)));
    }
}
