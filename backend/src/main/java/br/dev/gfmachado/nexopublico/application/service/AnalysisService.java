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
 * Numerical analyses: expensive to calculate and stable between data loads, hence cached. Each
 * new calculation goes through {@link HeavyQueries}, which limits how many run at the same time
 * and opens the transaction (30 s). A cached response does not open a transaction. sync = true:
 * identical concurrent requests wait for a single calculation.
 */
@Service
public class AnalysisService {

    private final GenerateProximityMapUsecase map;
    private final CalculateFrontOverlapUsecase overlap;
    private final CalculateBottlenecksUsecase bottlenecks;
    private final AnalyzeOutliersUsecase outliers;
    private final ListUnusualEntriesUsecase unusual;
    private final HeavyQueries heavy;

    /** Receives the analysis use cases and the limit on heavy queries. */
    public AnalysisService(
        GenerateProximityMapUsecase map,
        CalculateFrontOverlapUsecase overlap,
        CalculateBottlenecksUsecase bottlenecks,
        AnalyzeOutliersUsecase outliers,
        ListUnusualEntriesUsecase unusual,
        HeavyQueries heavy
    ) {
        this.heavy = heavy;
        this.map = map;
        this.overlap = overlap;
        this.bottlenecks = bottlenecks;
        this.outliers = outliers;
        this.unusual = unusual;
    }

    /** Cached in the use case itself; the database read goes through {@link ValuesByCategory}. */
    public AnalysisQueries.OutlierLab outliers(
        int year,
        Integer category,
        OutlierDetection.Criterion criterion
    ) {
        return outliers.execute(new AnalyzeOutliersUsecase.Input(year, category, criterion));
    }

    /** One page of unusual expense entries, calculated as a heavy query. */
    @Cacheable(value = "lancamentos-incomuns", sync = true)
    public Page<SpendingQueries.UnusualEntry> unusualEntries(ListUnusualEntriesUsecase.Input input) {
        return heavy.execute(() -> unusual.execute(input));
    }

    /** Proximity map of the deputies of a legislative term. */
    @Cacheable(value = "mapa-proximidade", sync = true)
    public AnalysisQueries.ProximityMap proximityMap(int term) {
        // B2: only the matrix read runs in the transaction (frees the connection); the heavy calculation (MDS,
        // k-medoids) comes outside it.
        return heavy.execute(
            () -> map.load(term),
            data -> map.calculate(term, data)
        );
    }

    /** Overlap between the parliamentary fronts of a legislative term. */
    @Cacheable(value = "sobreposicao-frentes", sync = true)
    public List<AnalysisQueries.Overlap> frontOverlap(int term, int minMembers, int limit) {
        // B2: reads the fronts in the transaction; the ~51 thousand pairs (Jaccard) are calculated outside it.
        var input = new CalculateFrontOverlapUsecase.Input(term, minMembers, limit);

        return heavy.execute(
            () -> overlap.read(term),
            fronts -> overlap.calculate(input, fronts)
        );
    }

    /** Bottlenecks in the processing of the year's legislative proposals, calculated as a heavy query. */
    @Cacheable(value = "gargalos", sync = true)
    public List<AnalysisQueries.Bottleneck> bottlenecks(int year, List<String> kinds, int minPassages) {
        return heavy.execute(
            () -> bottlenecks.execute(new CalculateBottlenecksUsecase.Input(year, kinds, minPassages))
        );
    }
}
