package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.dto.query.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.TermVoteMatrix;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.DeputyPort;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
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

    private final FindDeputyProfileUsecase profiles;
    private final TermVoteMatrix matrices;
    private final DeputyPort deputados;
    private final ExpensePort despesas;

    public CompareDeputiesUsecase(FindDeputyProfileUsecase profiles, TermVoteMatrix matrices,
                                    DeputyPort deputados, ExpensePort despesas) {
        this.profiles = profiles;
        this.matrices = matrices;
        this.deputados = deputados;
        this.despesas = despesas;
    }

    @Override
    public DeputyComparisonDTO execute(Input pedido) {
        List<DeputyQueries.ComparedProfile> items = pedido.ids().stream()
                .map(id -> profiles.execute(new FindDeputyProfileUsecase.Input(id, pedido.legislatura())))
                .toList();

        AgreementMatrix matrix = matrices.load(pedido.legislatura()).matrix();
        List<DeputyComparisonDTO.Pair> pairs = new ArrayList<>();
        for (int i = 0; i < pedido.ids().size(); i++) {
            for (int j = i + 1; j < pedido.ids().size(); j++) {
                Integer a = matrix.indexOf(pedido.ids().get(i));
                Integer b = matrix.indexOf(pedido.ids().get(j));
                int common = a == null || b == null ? 0 : matrix.inCommon(a, b);
                Double concordancia = common == 0 ? null : Math.round(1000.0 * matrix.agreed(a, b) / common) / 1000.0;
                pairs.add(new DeputyComparisonDTO.Pair(pedido.ids().get(i), pedido.ids().get(j), concordancia, common));
            }
        }
        return new DeputyComparisonDTO(pedido.legislatura(), items, pairs, pedido.ano(), gastos(pedido));
    }

    /** Totals por categoria, já agregados em leitura.gasto_mensal: uma consulta leve por deputado. */
    private List<DeputyComparisonDTO.Spending> gastos(Input pedido) {
        if (pedido.ano() == null) return List.of();
        return pedido.ids().stream()
                .map(id -> new DeputyComparisonDTO.Spending(id, deputados.findByChamberId(id)
                        .map(d -> despesas.totalsByCategory(d.id(), pedido.ano(), null))
                        .orElse(List.of())))
                .toList();
    }
}
