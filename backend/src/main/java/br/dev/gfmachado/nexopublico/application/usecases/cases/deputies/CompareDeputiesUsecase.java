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
 * Compares 2 to 4 deputies: profiles side by side, the vote agreement between each pair and,
 * with a year, each one's spending per category (which used to cost a full spending query per
 * deputy).
 */
@Component
public class CompareDeputiesUsecase implements Usecase<CompareDeputiesUsecase.Input, DeputyComparisonDTO> {

    /**
     * Carries the Chamber ids of the deputies, in the order of the comparison, and the
     * legislative term.
     *
     * @param year year of the spending; null to leave the spending out of the comparison
     */
    public record Input(
        List<Integer> ids,
        int term,
        Integer year
    ) {}

    private final FindDeputyProfileUsecase profiles;
    private final TermVoteMatrix matrices;
    private final DeputyPort deputies;
    private final ExpensePort expenses;

    /** Receives the profile lookup, the term's vote matrix and the deputy and expense stores. */
    public CompareDeputiesUsecase(
        FindDeputyProfileUsecase profiles,
        TermVoteMatrix matrices,
        DeputyPort deputies,
        ExpensePort expenses
    ) {
        this.profiles = profiles;
        this.matrices = matrices;
        this.deputies = deputies;
        this.expenses = expenses;
    }

    /**
     * Loads each profile, in the order of the ids, before the pair agreements and the spending.
     *
     * @throws br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException (404) when a
     *     deputy does not exist
     */
    @Override
    public DeputyComparisonDTO execute(Input input) {
        List<DeputyQueries.ComparedProfile> items = (input.ids()
            .stream()
            .map(id -> profiles.execute(new FindDeputyProfileUsecase.Input(id, input.term())))
            .toList()
        );

        AgreementMatrix matrix = matrices.load(input.term()).matrix();
        List<DeputyComparisonDTO.Pair> pairs = pairs(matrix, input.ids());

        return new DeputyComparisonDTO(
            input.term(),
            items,
            pairs,
            input.year(),
            spending(input)
        );
    }

    /**
     * Agreement of each pair, in the order of the ids: the share of the voting events in common
     * where both voted alike, rounded to 3 decimal places. The agreement is null when the pair
     * shares no voting event, which includes a deputy without votes in the term.
     */
    private static List<DeputyComparisonDTO.Pair> pairs(AgreementMatrix matrix, List<Integer> ids) {
        List<DeputyComparisonDTO.Pair> pairs = new ArrayList<>();

        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                Integer a = matrix.indexOf(ids.get(i));
                Integer b = matrix.indexOf(ids.get(j));
                int common = a == null || b == null ? 0 : matrix.inCommon(a, b);

                Double agreement = (common == 0
                    ? null
                    : Math.round(1000.0 * matrix.agreed(a, b) / common) / 1000.0
                );

                pairs.add(
                    new DeputyComparisonDTO.Pair(
                        ids.get(i),
                        ids.get(j),
                        agreement,
                        common
                    )
                );
            }
        }
        return pairs;
    }

    /**
     * Totals per category, already aggregated in {@code leitura.gasto_mensal}: one light query per
     * deputy, in the order of the ids. Empty without a year; a deputy not found gets no totals.
     */
    private List<DeputyComparisonDTO.Spending> spending(Input input) {
        if (input.year() == null) {
            return List.of();
        }

        return (
            input.ids()
            .stream()
            .map(
                id -> new DeputyComparisonDTO.Spending(
                    id,
                    (deputies.findByChamberId(id)
                        .map(d -> expenses.totalsByCategory(d.id(), input.year(), null))
                        .orElse(List.of())
                    )
                )
            )
            .toList()
        );
    }
}
