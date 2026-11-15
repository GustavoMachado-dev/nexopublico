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

    /** @param year Ano dos gastos; null para não compará-los. */
    public record Input(List<Integer> ids, int term, Integer year) {}

    private final FindDeputyProfileUsecase profiles;
    private final TermVoteMatrix matrices;
    private final DeputyPort deputies;
    private final ExpensePort expenses;

    public CompareDeputiesUsecase(FindDeputyProfileUsecase profiles, TermVoteMatrix matrices,
                                    DeputyPort deputies, ExpensePort expenses) {
        this.profiles = profiles;
        this.matrices = matrices;
        this.deputies = deputies;
        this.expenses = expenses;
    }

    @Override
    public DeputyComparisonDTO execute(Input input) {
        List<DeputyQueries.ComparedProfile> items = input.ids().stream()
                .map(id -> profiles.execute(new FindDeputyProfileUsecase.Input(id, input.term())))
                .toList();

        AgreementMatrix matrix = matrices.load(input.term()).matrix();
        List<DeputyComparisonDTO.Pair> pairs = new ArrayList<>();
        for (int i = 0; i < input.ids().size(); i++) {
            for (int j = i + 1; j < input.ids().size(); j++) {
                Integer a = matrix.indexOf(input.ids().get(i));
                Integer b = matrix.indexOf(input.ids().get(j));
                int common = a == null || b == null ? 0 : matrix.inCommon(a, b);
                Double agreement = common == 0 ? null : Math.round(1000.0 * matrix.agreed(a, b) / common) / 1000.0;
                pairs.add(new DeputyComparisonDTO.Pair(input.ids().get(i), input.ids().get(j), agreement, common));
            }
        }
        return new DeputyComparisonDTO(input.term(), items, pairs, input.year(), spending(input));
    }

    /** Totals por categoria, já agregados em leitura.gasto_mensal: uma consulta leve por deputado. */
    private List<DeputyComparisonDTO.Spending> spending(Input input) {
        if (input.year() == null) return List.of();
        return input.ids().stream()
                .map(id -> new DeputyComparisonDTO.Spending(id, deputies.findByChamberId(id)
                        .map(d -> expenses.totalsByCategory(d.id(), input.year(), null))
                        .orElse(List.of())))
                .toList();
    }
}
