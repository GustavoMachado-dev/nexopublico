package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/** Lists, page by page, the entries above their own category's threshold under the chosen criterion. */
@Component
public class ListUnusualEntriesUsecase implements Usecase<ListUnusualEntriesUsecase.Input, Page<SpendingQueries.UnusualEntry>> {

    /**
     * Carries the year, the category filter (null for all), the detection criterion, the sort
     * order and the page, counted from 1, with its number of items.
     */
    public record Input(
        int year,
        Integer category,
        OutlierDetection.Criterion criterion,
        String order,
        int page,
        int items
    ) {}

    private final AnalyzeOutliersUsecase laboratory;
    private final SpendingQueryPort spending;

    /** Receives the outlier lab, which supplies the thresholds, and the spending queries. */
    public ListUnusualEntriesUsecase(AnalyzeOutliersUsecase laboratory, SpendingQueryPort spending) {
        this.laboratory = laboratory;
        this.spending = spending;
    }

    /** Takes the thresholds from the whole-year lab before querying the entries above them. */
    @Override
    public Page<SpendingQueries.UnusualEntry> execute(Input input) {
        // The thresholds come from the whole-year lab (cached); they do not depend on the filtered category.
        AnalysisQueries.OutlierLab lab = laboratory.execute(
            new AnalyzeOutliersUsecase.Input(
                input.year(),
                null,
                input.criterion()
            )
        );

        Map<Integer, long[]> limits = limits(lab);

        return spending.unusualEntries(
            new SpendingQueries.UnusualEntriesFilter(
                input.year(),
                limits,
                input.category(),
                input.order(),
                input.page(),
                input.items()
            )
        );
    }

    /** Threshold and median, in this order, of each category that has a threshold, by category id. */
    private static Map<Integer, long[]> limits(AnalysisQueries.OutlierLab lab) {
        Map<Integer, long[]> limits = new HashMap<>();

        for (AnalysisQueries.CategoryOutliers c : lab.categories()) {
            if (c.summary().limit() != null) {
                limits.put(
                    c.id(),
                    new long[]{
                        c.summary().limit(),
                        c.summary().median()
                    }
                );
            }
        }
        return limits;
    }
}
