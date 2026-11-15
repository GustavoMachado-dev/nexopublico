package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.dto.consulta.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.TermVoteMatrix;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.DeputyPort;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Compara de 2 a 4 deputados: perfis lado a lado, a concordância de voto entre cada par e, com um ano, os
 * gastos por categoria de cada um (o que antes custava uma consulta completa de gastos por deputado).
 */
@Component
public class CompareDeputiesUsecase implements Usecase<CompareDeputiesUsecase.Input, DeputyComparisonDTO> {

    /** @param ano Ano dos gastos; null para não compará-los. */
    public record Input(List<Integer> ids, int legislatura, Integer ano) {}

    private final FindDeputyProfileUsecase perfis;
    private final TermVoteMatrix matrizes;
    private final DeputyPort deputados;
    private final ExpensePort despesas;

    public CompareDeputiesUsecase(FindDeputyProfileUsecase perfis, TermVoteMatrix matrizes,
                                    DeputyPort deputados, ExpensePort despesas) {
        this.perfis = perfis;
        this.matrizes = matrizes;
        this.deputados = deputados;
        this.despesas = despesas;
    }

    @Override
    public DeputyComparisonDTO executar(Input pedido) {
        List<DeputyQueries.ComparedProfile> lista = pedido.ids().stream()
                .map(id -> perfis.executar(new FindDeputyProfileUsecase.Input(id, pedido.legislatura())))
                .toList();

        AgreementMatrix matriz = matrizes.carregar(pedido.legislatura()).matriz();
        List<DeputyComparisonDTO.Pair> pares = new ArrayList<>();
        for (int i = 0; i < pedido.ids().size(); i++) {
            for (int j = i + 1; j < pedido.ids().size(); j++) {
                Integer a = matriz.indiceDe(pedido.ids().get(i));
                Integer b = matriz.indiceDe(pedido.ids().get(j));
                int comum = a == null || b == null ? 0 : matriz.emComum(a, b);
                Double concordancia = comum == 0 ? null : Math.round(1000.0 * matriz.concordaram(a, b) / comum) / 1000.0;
                pares.add(new DeputyComparisonDTO.Pair(pedido.ids().get(i), pedido.ids().get(j), concordancia, comum));
            }
        }
        return new DeputyComparisonDTO(pedido.legislatura(), lista, pares, pedido.ano(), gastos(pedido));
    }

    /** Totals por categoria, já agregados em leitura.gasto_mensal: uma consulta leve por deputado. */
    private List<DeputyComparisonDTO.Spending> gastos(Input pedido) {
        if (pedido.ano() == null) return List.of();
        return pedido.ids().stream()
                .map(id -> new DeputyComparisonDTO.Spending(id, deputados.buscarPorIdCamara(id)
                        .map(d -> despesas.totaisPorCategoria(d.id(), pedido.ano(), null))
                        .orElse(List.of())))
                .toList();
    }
}
