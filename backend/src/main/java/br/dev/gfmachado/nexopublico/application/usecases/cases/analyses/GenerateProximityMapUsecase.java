package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.rule.KMedoidsClustering;
import br.dev.gfmachado.nexopublico.core.rule.MultidimensionalScaling;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Voting proximity map: each deputy becomes a point on a plane, and those who vote alike end
 * up close together.
 *
 * Pipeline: agreement matrix (bitsets) → distances (1 − agreement) → classical
 * multidimensional scaling in 2 dimensions. Only deputies with enough votes for the position
 * to be reliable are included: at least 10% of the voting events (minimum 20).
 *
 * Over the same distances (not over the plane), groups the deputies by k-medoids for k from 2
 * to {@link #MAX_K_TESTED} and measures the silhouette of each k. Only the groupings up to
 * {@link #MAX_K_MAP} go to the map: beyond that, the group colors are no longer
 * distinguishable in the scatter plot.
 */
@Component
public class GenerateProximityMapUsecase implements Usecase<Integer, AnalysisQueries.ProximityMap> {

    /** Minimum voting events in common for the agreement of a pair to count. */
    static final int MIN_IN_COMMON = 10;

    /** Largest number of groups shown on the map. */
    static final int MAX_K_MAP = 3;

    /** Largest number of groups whose silhouette is measured. */
    static final int MAX_K_TESTED = 6;

    private final TermVoteMatrix matrices;

    /** Uses the cached vote matrix of each term. */
    public GenerateProximityMapUsecase(TermVoteMatrix matrices) {
        this.matrices = matrices;
    }

    /** Reads the term's matrix before the calculation. */
    @Override
    public AnalysisQueries.ProximityMap execute(Integer term) {
        return calculate(term, load(term));
    }

    /**
     * Reads the vote matrix and the deputies, apart from the calculation so as not to hold a
     * connection during CPU work.
     */
    public TermVoteMatrix.AnalysisBase load(int term) {
        return matrices.load(term);
    }

    /**
     * Calculates the map (MDS, k-medoids, silhouette) over the data already read, without touching
     * the database. With fewer than 3 included deputies, the map comes back empty.
     */
    public AnalysisQueries.ProximityMap calculate(int term, TermVoteMatrix.AnalysisBase data) {
        AgreementMatrix matrix = data.matrix();
        int minVotes = Math.max(20, matrix.votingEvents() / 10);

        int[] included = (IntStream.range(0, matrix.deputies())
            .filter(i -> matrix.votes(i) >= minVotes)
            .toArray()
        );

        if (included.length < 3) {
            return new AnalysisQueries.ProximityMap(
                term,
                matrix.votingEvents(),
                0,
                0,
                0,
                0,
                List.of(),
                List.of(),
                List.of(),
                0,
                List.of()
            );
        }

        double[][] d = matrix.distances(included, MIN_IN_COMMON);
        MultidimensionalScaling.Result r = MultidimensionalScaling.classic(d, 2);

        List<AnalysisQueries.Silhouette> silhouettes = new ArrayList<>();
        List<AnalysisQueries.Clustering> groupings = new ArrayList<>();
        List<int[]> labels = new ArrayList<>();
        int maxK = Math.min(MAX_K_TESTED, included.length - 1);

        for (int k = 2; k <= maxK; k++) {
            KMedoidsClustering.Result a = KMedoidsClustering.group(d, k);
            double s = round(KMedoidsClustering.silhouette(d, a.groups(), k));
            silhouettes.add(new AnalysisQueries.Silhouette(k, s));

            if (k <= MAX_K_MAP) {
                labels.add(a.groups());

                groupings.add(
                    new AnalysisQueries.Clustering(
                        k,
                        s,
                        groups(matrix, data, included, a, k)
                    )
                );
            }
        }

        int suggestedK = (groupings
            .stream()
            .max(Comparator.comparingDouble(AnalysisQueries.Clustering::silhouette))
            .map(AnalysisQueries.Clustering::k)
            .orElse(0)
        );

        List<AnalysisQueries.Point> points = points(matrix, data, included, r, labels);

        return new AnalysisQueries.ProximityMap(
            term,
            matrix.votingEvents(),
            points.size(),
            round(r.explainedVariance()),
            round(r.variances()[0]),
            round(r.variances()[1]),
            points,
            groupings,
            silhouettes,
            suggestedK,
            parties(matrix, data, included)
        );
    }

    /**
     * One point per included deputy, in the order of {@code included}: plane coordinates, vote
     * count and the deputy's group in each grouping shown on the map. Name, party and state are
     * null for a deputy missing from the term's list.
     */
    private static List<AnalysisQueries.Point> points(
        AgreementMatrix matrix,
        TermVoteMatrix.AnalysisBase data,
        int[] included,
        MultidimensionalScaling.Result r,
        List<int[]> labels
    ) {
        List<AnalysisQueries.Point> points = new ArrayList<>();

        for (int i = 0; i < included.length; i++) {
            int id = matrix.deputyInIndex(included[i]);
            AnalysisQueries.DeputyRef info = data.deputies().get(id);
            int[] groups = new int[labels.size()];

            for (int a = 0; a < labels.size(); a++) {
                groups[a] = labels.get(a)[i];
            }

            points.add(
                new AnalysisQueries.Point(
                    id,
                    info == null ? null : info.name(),
                    info == null ? null : info.party(),
                    info == null ? null : info.stateCode(),
                    round(r.coordinates()[i][0]),
                    round(r.coordinates()[i][1]),
                    matrix.votes(included[i]),
                    groups
                )
            );
        }
        return points;
    }

    /**
     * Groups of a k-medoids result: size, medoid deputy and the mean agreement of the group with
     * each group, itself included. The medoid's name is null when the deputy is missing from the
     * term's list.
     */
    private static List<AnalysisQueries.Group> groups(
        AgreementMatrix matrix,
        TermVoteMatrix.AnalysisBase data,
        int[] included,
        KMedoidsClustering.Result a,
        int k
    ) {
        List<List<Integer>> members = new ArrayList<>();

        for (int g = 0; g < k; g++) {
            members.add(new ArrayList<>());
        }

        for (int i = 0; i < included.length; i++) {
            members.get(a.groups()[i]).add(included[i]);
        }

        List<AnalysisQueries.Group> groups = new ArrayList<>();

        for (int g = 0; g < k; g++) {
            double[] agreement = new double[k];

            for (int h = 0; h < k; h++) {
                agreement[h] = round(averageAgreement(matrix, members.get(g), members.get(h)));
            }

            int medoidId = matrix.deputyInIndex(included[a.medoids()[g]]);
            AnalysisQueries.DeputyRef info = data.deputies().get(medoidId);
            
            groups.add(
                new AnalysisQueries.Group(
                    g,
                    members.get(g).size(),
                    medoidId,
                    info == null ? null : info.name(),
                    agreement
                )
            );
        }
        return groups;
    }

    /**
     * Mean internal agreement of each party with at least two included deputies, largest parties
     * first. Deputies without a known party are grouped as "Partido não informado".
     */
    private static List<AnalysisQueries.PartyAgreement> parties(
        AgreementMatrix matrix,
        TermVoteMatrix.AnalysisBase data,
        int[] included
    ) {
        Map<String, List<Integer>> byParty = new LinkedHashMap<>();

        for (int i : included) {
            AnalysisQueries.DeputyRef info = data.deputies().get(matrix.deputyInIndex(i));

            String party = (info == null || info.party() == null
                ? "Partido não informado"
                : info.party()
            );
            byParty.computeIfAbsent(party, p -> new ArrayList<>()).add(i);
        }

        return (
            byParty.entrySet()
            .stream()
            .filter(e -> e.getValue().size() >= 2)
            .map(
                e -> new AnalysisQueries.PartyAgreement(
                    e.getKey(),
                    e.getValue().size(),
                    round(averageAgreement(matrix, e.getValue(), e.getValue()))
                )
            )
            .sorted(Comparator.comparingInt(AnalysisQueries.PartyAgreement::deputies).reversed())
            .toList()
        );
    }

    /**
     * Mean agreement between distinct pairs, one deputy from each group, ignoring pairs with fewer
     * than {@link #MIN_IN_COMMON} voting events in common.
     *
     * @return the mean, or NaN when no pair counts
     */
    private static double averageAgreement(
        AgreementMatrix matrix,
        List<Integer> groupA,
        List<Integer> groupB
    ) {
        double sum = 0;
        int pairs = 0;

        for (int i : groupA) {
            for (int j : groupB) {
                if (i == j) {
                    continue;
                }

                double c = matrix.agreement(i, j, MIN_IN_COMMON);

                if (Double.isNaN(c)) {
                    continue;
                }

                sum += c;
                pairs++;
            }
        }
        return pairs == 0 ? Double.NaN : sum / pairs;
    }

    /** Rounds to 4 decimal places; NaN stays NaN. */
    private static double round(double v) {
        return Double.isNaN(v) ? v : Math.round(v * 10_000) / 10_000.0;
    }
}
