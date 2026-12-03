package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Outlier lab: applies the chosen criterion to each expense category of the year, the category
 * being the comparison group, and builds the histogram of the requested category.
 *
 * Cached per request, since the data only changes with data loads, which clear the caches: the
 * paginated list of entries reuses the thresholds without recalculating them. The cache lives
 * here, and not in the service, because the service calls this use case from two methods and
 * Spring's cache does not apply to calls within the same class.
 */
@Component
public class AnalyzeOutliersUsecase implements Usecase<AnalyzeOutliersUsecase.Input, AnalysisQueries.OutlierLab> {

    /**
     * Carries the year, the category whose histogram is built (null for none) and the detection
     * criterion. It is also the cache key.
     */
    public record Input(
        int year,
        Integer category,
        OutlierDetection.Criterion criterion
    ) {}

    /** Number of bins of the category histogram. */
    static final int HISTOGRAM_BINS = 30;

    private final ValuesByCategory valuesByCategory;
    private final SpendingQueryPort spending;

    /** Receives the cached yearly amounts by category and the spending queries with the category names. */
    public AnalyzeOutliersUsecase(ValuesByCategory valuesByCategory, SpendingQueryPort spending) {
        this.valuesByCategory = valuesByCategory;
        this.spending = spending;
    }

    /**
     * Summarizes each category with entries, in {@link #MOST_ABOVE_FIRST} order, and adds up the
     * totals over all categories. A category without a name is called "Categoria" plus its id.
     */
    @Override
    @Cacheable(value = "outliers", sync = true)
    public AnalysisQueries.OutlierLab execute(Input input) {
        Map<Integer, long[]> values = valuesByCategory.ofYear(input.year());
        Map<Integer, String> names = spending.categories();

        List<AnalysisQueries.CategoryOutliers> categories = values.entrySet().stream()
                .map(e -> new AnalysisQueries.CategoryOutliers(e.getKey(), names.getOrDefault(e.getKey(), "Categoria " + e.getKey()),
                        OutlierDetection.summarize(e.getValue(), input.criterion())))
                .filter(c -> c.summary().quantity() > 0)
                .sorted(Comparator.comparingInt((AnalysisQueries.CategoryOutliers c) -> c.summary().above()).reversed()
                        .thenComparing(AnalysisQueries.CategoryOutliers::name))
                .toList();

        int entries = 0, evaluatedCount = 0, above = 0;
        long valueAbove = 0;

        for (AnalysisQueries.CategoryOutliers c : categories) {
            OutlierDetection.Summary r = c.summary();
            entries += r.quantity();
            if (r.limit() != null) evaluatedCount += r.quantity();
            above += r.above();
            valueAbove += r.valueAbove();
        }

        List<OutlierDetection.Bin> histogram = List.of();
        if (input.category() != null && values.containsKey(input.category())) {
            Long limit = categories.stream().filter(c -> c.id() == input.category()).findFirst()
                    .map(c -> c.summary().limit()).orElse(null);
            histogram = OutlierDetection.histogram(values.get(input.category()), limit, HISTOGRAM_BINS);
        }
        return new AnalysisQueries.OutlierLab(input.year(), input.criterion(), input.category(), entries,
                evaluatedCount, above, valueAbove, categories, histogram);
    }
}
