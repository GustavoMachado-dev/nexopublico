package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.SpendingQueryPort;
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

    private final AnalyzeOutliersUsecase laboratorio;
    private final SpendingQueryPort gastos;

    public ListUnusualEntriesUsecase(AnalyzeOutliersUsecase laboratorio, SpendingQueryPort gastos) {
        this.laboratorio = laboratorio;
        this.gastos = gastos;
    }

    @Override
    public Page<SpendingQueries.UnusualEntry> executar(Input pedido) {
        // Os limites saem do laboratório do ano inteiro (em cache), não dependem da categoria filtrada.
        AnalysisQueries.OutlierLab lab = laboratorio.executar(
                new AnalyzeOutliersUsecase.Input(pedido.ano(), null, pedido.criterio()));
        Map<Integer, long[]> limites = new HashMap<>();
        for (AnalysisQueries.CategoryOutliers c : lab.categorias()) {
            if (c.resumo().limite() != null) limites.put(c.id(), new long[]{c.resumo().limite(), c.resumo().mediana()});
        }
        return gastos.lancamentosIncomuns(new SpendingQueries.UnusualEntriesFilter(pedido.ano(), limites, pedido.categoria(),
                pedido.ordem(), pedido.pagina(), pedido.itens()));
    }
}
