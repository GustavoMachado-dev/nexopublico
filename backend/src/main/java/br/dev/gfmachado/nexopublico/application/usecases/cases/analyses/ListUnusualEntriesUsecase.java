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

/** Lançamentos acima do limite da própria categoria, no critério escolhido, com paginação. */
@Component
public class ListUnusualEntriesUsecase
        implements Usecase<ListUnusualEntriesUsecase.Input, Page<SpendingQueries.UnusualEntry>> {

    public record Input(int ano, Integer categoria, OutlierDetection.Criterion criterio, String ordem, int pagina,
                         int itens) {}

    private final AnalyzeOutliersUsecase laboratory;
    private final SpendingQueryPort gastos;

    public ListUnusualEntriesUsecase(AnalyzeOutliersUsecase laboratory, SpendingQueryPort gastos) {
        this.laboratory = laboratory;
        this.gastos = gastos;
    }

    @Override
    public Page<SpendingQueries.UnusualEntry> execute(Input pedido) {
        // Os limites saem do laboratório do ano inteiro (em cache), não dependem da categoria filtrada.
        AnalysisQueries.OutlierLab lab = laboratory.execute(
                new AnalyzeOutliersUsecase.Input(pedido.ano(), null, pedido.criterio()));
        Map<Integer, long[]> limits = new HashMap<>();
        for (AnalysisQueries.CategoryOutliers c : lab.categorias()) {
            if (c.resumo().limite() != null) limits.put(c.id(), new long[]{c.resumo().limite(), c.resumo().mediana()});
        }
        return gastos.unusualEntries(new SpendingQueries.UnusualEntriesFilter(pedido.ano(), limits, pedido.categoria(),
                pedido.ordem(), pedido.pagina(), pedido.itens()));
    }
}
