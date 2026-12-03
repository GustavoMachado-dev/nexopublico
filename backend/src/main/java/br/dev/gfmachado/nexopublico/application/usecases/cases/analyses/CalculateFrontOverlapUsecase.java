package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.SortedIdSets;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pairs of fronts with the most members in common (Jaccard index), which reveal thematic
 * caucuses. Compares all pairs in memory (~320 fronts → ~51 thousand pairs), intersecting
 * sorted arrays.
 */
@Component
public class CalculateFrontOverlapUsecase implements Usecase<CalculateFrontOverlapUsecase.Input, List<AnalysisQueries.Overlap>> {

    /**
     * Carries the legislative term, the minimum front size and the maximum number of pairs returned.
     *
     * @param minMembers fronts smaller than this are left out, since small overlaps are noise
     */
    public record Input(
        int term,
        int minMembers,
        int limit
    ) {}

    private final AnalysisQueryPort port;

    /** Uses the analysis queries to read the members of each front. */
    public CalculateFrontOverlapUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    /** Reads the members of the term's fronts before the calculation. */
    @Override
    public List<AnalysisQueries.Overlap> execute(Input input) {
        return calculate(input, read(input.term()));
    }

    /** Reads the members of each front, apart from the calculation so no connection is held during CPU work. */
    public List<AnalysisQueries.FrontMembers> read(int term) {
        return port.frontMembers(term);
    }

    /**
     * Compares every pair of fronts with enough members over the data already read, without
     * touching the database. Pairs with no member in common are left out; the others come sorted
     * by Jaccard index, highest first, up to the requested limit.
     *
     * @param everyOne members of each front, as read by {@link #read}, with sorted member ids
     */
    public List<AnalysisQueries.Overlap> calculate(Input input, List<AnalysisQueries.FrontMembers> everyOne) {
        List<AnalysisQueries.FrontMembers> fronts = (everyOne
            .stream()
            .filter(f -> f.deputies().length >= input.minMembers())
            .toList()
        );

        List<AnalysisQueries.Overlap> pairs = new ArrayList<>();
        
        for (int i = 0; i < fronts.size(); i++) {
            for (int j = i + 1; j < fronts.size(); j++) {
                AnalysisQueries.FrontMembers a = fronts.get(i);
                AnalysisQueries.FrontMembers b = fronts.get(j);
                int common = SortedIdSets.intersectionSize(a.deputies(), b.deputies());

                if (common == 0) {
                    continue;
                }

                pairs.add(overlap(a, b, common));
            }
        }

        pairs.sort(Comparator.comparingDouble(AnalysisQueries.Overlap::jaccard).reversed());
        return pairs.subList(0, Math.min(input.limit(), pairs.size()));
    }

    /** Overlap of two fronts with members in common, with the Jaccard index rounded to 3 decimal places. */
    private static AnalysisQueries.Overlap overlap(
        AnalysisQueries.FrontMembers a,
        AnalysisQueries.FrontMembers b,
        int common
    ) {
        double jaccard = (double) common / (a.deputies().length + b.deputies().length - common);
        return new AnalysisQueries.Overlap(
            new Refs.ParliamentaryFrontRef(a.frontId(), a.title()),
            new Refs.ParliamentaryFrontRef(b.frontId(), b.title()),
            Math.round(jaccard * 1000) / 1000.0,
            common,
            a.deputies().length,
            b.deputies().length
        );
    }
}
