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
 * Laboratório de outliers: aplica o critério escolhido a cada categoria de despesa do ano (a categoria é o grupo
 * de comparação) e, se uma categoria for pedida, monta o histograma dela.
 *
 * Em cache por pedido (os dados só mudam nas cargas, que limpam os caches): a listagem paginada dos lançamentos
 * reaproveita os limites sem recalcular. O cache fica aqui, e não no serviço, porque o serviço chama este caso de
 * uso a partir de dois métodos e o cache do Spring não vale para chamadas dentro da mesma classe.
 */
@Component
public class AnalyzeOutliersUsecase implements Usecase<AnalyzeOutliersUsecase.Input, AnalysisQueries.OutlierLab> {

    public record Input(int ano, Integer categoria, OutlierDetection.Criterion criterio) {}

    static final int HISTOGRAM_BINS = 30;

    private final ValuesByCategory valuesByCategory;
    private final SpendingQueryPort gastos;

    public AnalyzeOutliersUsecase(ValuesByCategory valuesByCategory, SpendingQueryPort gastos) {
        this.valuesByCategory = valuesByCategory;
        this.gastos = gastos;
    }

    @Override
    @Cacheable(value = "outliers", sync = true)
    public AnalysisQueries.OutlierLab execute(Input pedido) {
        Map<Integer, long[]> valores = valuesByCategory.ofYear(pedido.ano());
        Map<Integer, String> names = gastos.categorias();

        List<AnalysisQueries.CategoryOutliers> categorias = valores.entrySet().stream()
                .map(e -> new AnalysisQueries.CategoryOutliers(e.getKey(), names.getOrDefault(e.getKey(), "Categoria " + e.getKey()),
                        OutlierDetection.summarize(e.getValue(), pedido.criterio())))
                .filter(c -> c.resumo().quantidade() > 0)
                .sorted(Comparator.comparingInt((AnalysisQueries.CategoryOutliers c) -> c.resumo().acima()).reversed()
                        .thenComparing(AnalysisQueries.CategoryOutliers::nome))
                .toList();

        int lancamentos = 0, avaliados = 0, acima = 0;
        long valorAcima = 0;
        for (AnalysisQueries.CategoryOutliers c : categorias) {
            OutlierDetection.Summary r = c.resumo();
            lancamentos += r.quantidade();
            if (r.limite() != null) avaliados += r.quantidade();
            acima += r.acima();
            valorAcima += r.valorAcima();
        }

        List<OutlierDetection.Bin> histograma = List.of();
        if (pedido.categoria() != null && valores.containsKey(pedido.categoria())) {
            Long limite = categorias.stream().filter(c -> c.id() == pedido.categoria()).findFirst()
                    .map(c -> c.resumo().limite()).orElse(null);
            histograma = OutlierDetection.histograma(valores.get(pedido.categoria()), limite, HISTOGRAM_BINS);
        }
        return new AnalysisQueries.OutlierLab(pedido.ano(), pedido.criterio(), pedido.categoria(), lancamentos,
                avaliados, acima, valorAcima, categorias, histograma);
    }
}
