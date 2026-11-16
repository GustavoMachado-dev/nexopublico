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

/** Entries above their own category's threshold, under the chosen criterion, with pagination. */
@Component
public class ListUnusualEntriesUsecase
        implements Usecase<ListUnusualEntriesUsecase.Input, Page<SpendingQueries.UnusualEntry>> {

    public record Input(int year, Integer category, OutlierDetection.Criterion criterion, String order, int page,
                         int items) {}

    private final AnalyzeOutliersUsecase laboratory;
    private final SpendingQueryPort spending;

    public ListUnusualEntriesUsecase(AnalyzeOutliersUsecase laboratory, SpendingQueryPort spending) {
        this.laboratory = laboratory;
        this.spending = spending;
    }

    @Override
    public Page<SpendingQueries.UnusualEntry> execute(Input input) {
        // The thresholds come from the whole-year lab (cached); they do not depend on the filtered category.
        AnalysisQueries.OutlierLab lab = laboratory.execute(
                new AnalyzeOutliersUsecase.Input(input.year(), null, input.criterion()));
        Map<Integer, long[]> limits = new HashMap<>();
        for (AnalysisQueries.CategoryOutliers c : lab.categories()) {
            if (c.summary().limit() != null) limits.put(c.id(), new long[]{c.summary().limit(), c.summary().median()});
        }
        return spending.unusualEntries(new SpendingQueries.UnusualEntriesFilter(input.year(), limits, input.category(),
                input.order(), input.page(), input.items()));
    }
}
