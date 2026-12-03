package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.TermVoteMatrix;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Deputies who most often vote the same as a given deputy in the Plenary (agreement on voting events in common). */
@Component
public class FindSimilarDeputiesUsecase implements Usecase<FindSimilarDeputiesUsecase.Input, List<AnalysisQueries.Similarity>> {

    /**
     * Carries the deputy's Chamber id, the legislative term and the maximum number of deputies
     * returned.
     *
     * @param mostDifferent sorts from least to most similar
     */
    public record Input(
        int deputyId,
        int term,
        int limit,
        boolean mostDifferent
    ) {}

    /** Minimum voting events in common for the agreement to be considered. */
    static final int MIN_IN_COMMON = 30;

    private final TermVoteMatrix matrices;

    /** Uses the cached vote matrix of each term. */
    public FindSimilarDeputiesUsecase(TermVoteMatrix matrices) {
        this.matrices = matrices;
    }

    /**
     * Compares the deputy with every other deputy of the term that shares at least
     * {@link #MIN_IN_COMMON} voting events. The agreement is rounded to 3 decimal places; name,
     * party and state are null for a deputy missing from the term's list.
     *
     * @throws ResourceNotFoundException (404) when the deputy has no votes in the term
     */
    @Override
    public List<AnalysisQueries.Similarity> execute(Input p) {
        TermVoteMatrix.AnalysisBase data = matrices.load(p.term());
        AgreementMatrix matrix = data.matrix();
        Integer target = matrix.indexOf(p.deputyId());

        if (target == null) {
            throw new ResourceNotFoundException("votos do deputado na legislatura", p.deputyId());
        }

        List<AnalysisQueries.Similarity> all = new ArrayList<>();

        for (int i = 0; i < matrix.deputies(); i++) {
            if (i == target) {
                continue;
            }

            int common = matrix.inCommon(target, i);

            if (common < MIN_IN_COMMON) {
                continue;
            }

            int id = matrix.deputyInIndex(i);
            AnalysisQueries.DeputyRef info = data.deputies().get(id);

            all.add(
                new AnalysisQueries.Similarity(
                    id,
                    info == null ? null : info.name(),
                    info == null ? null : info.party(),
                    info == null ? null : info.stateCode(),
                    Math.round(1000.0 * matrix.agreed(target, i) / common) / 1000.0,
                    common
                )
            );
        }

        Comparator<AnalysisQueries.Similarity> order = Comparator.comparingDouble(AnalysisQueries.Similarity::agreement);
        all.sort(p.mostDifferent() ? order : order.reversed());
        return all.subList(0, Math.min(p.limit(), all.size()));
    }
}
