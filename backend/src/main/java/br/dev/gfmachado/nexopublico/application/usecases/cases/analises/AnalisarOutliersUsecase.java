package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaGastosPorta;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;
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
public class AnalisarOutliersUsecase implements Usecase<AnalisarOutliersUsecase.Pedido, AnalisesConsulta.LaboratorioOutliers> {

    public record Pedido(int ano, Integer categoria, DeteccaoOutliers.Criterio criterio) {}

    static final int FAIXAS_HISTOGRAMA = 30;

    private final ValoresPorCategoria valoresPorCategoria;
    private final ConsultaGastosPorta gastos;

    public AnalisarOutliersUsecase(ValoresPorCategoria valoresPorCategoria, ConsultaGastosPorta gastos) {
        this.valoresPorCategoria = valoresPorCategoria;
        this.gastos = gastos;
    }

    @Override
    @Cacheable(value = "outliers", sync = true)
    public AnalisesConsulta.LaboratorioOutliers executar(Pedido pedido) {
        Map<Integer, long[]> valores = valoresPorCategoria.doAno(pedido.ano());
        Map<Integer, String> nomes = gastos.categorias();

        List<AnalisesConsulta.CategoriaOutliers> categorias = valores.entrySet().stream()
                .map(e -> new AnalisesConsulta.CategoriaOutliers(e.getKey(), nomes.getOrDefault(e.getKey(), "Categoria " + e.getKey()),
                        DeteccaoOutliers.resumir(e.getValue(), pedido.criterio())))
                .filter(c -> c.resumo().quantidade() > 0)
                .sorted(Comparator.comparingInt((AnalisesConsulta.CategoriaOutliers c) -> c.resumo().acima()).reversed()
                        .thenComparing(AnalisesConsulta.CategoriaOutliers::nome))
                .toList();

        int lancamentos = 0, avaliados = 0, acima = 0;
        long valorAcima = 0;
        for (AnalisesConsulta.CategoriaOutliers c : categorias) {
            DeteccaoOutliers.Resumo r = c.resumo();
            lancamentos += r.quantidade();
            if (r.limite() != null) avaliados += r.quantidade();
            acima += r.acima();
            valorAcima += r.valorAcima();
        }

        List<DeteccaoOutliers.Faixa> histograma = List.of();
        if (pedido.categoria() != null && valores.containsKey(pedido.categoria())) {
            Long limite = categorias.stream().filter(c -> c.id() == pedido.categoria()).findFirst()
                    .map(c -> c.resumo().limite()).orElse(null);
            histograma = DeteccaoOutliers.histograma(valores.get(pedido.categoria()), limite, FAIXAS_HISTOGRAMA);
        }
        return new AnalisesConsulta.LaboratorioOutliers(pedido.ano(), pedido.criterio(), pedido.categoria(), lancamentos,
                avaliados, acima, valorAcima, categorias, histograma);
    }
}
