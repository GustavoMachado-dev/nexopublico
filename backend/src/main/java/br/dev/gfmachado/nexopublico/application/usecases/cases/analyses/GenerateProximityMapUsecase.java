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
 * Mapa de proximidade de voto: cada deputado vira um ponto num plano, e quem vota parecido fica perto.
 *
 * Pipeline: matriz de concordância (bitsets) → distâncias (1 − concordância) → escalonamento
 * multidimensional clássico em 2 dimensões. Entram só deputados com votos suficientes para a posição
 * ser confiável: pelo menos 10% das votações (mínimo 20).
 *
 * Sobre as mesmas distâncias (não sobre o plano), agrupa os deputados por k-medoides para k de 2 a
 * {@link #MAX_K_TESTED} e mede a silhueta de cada k. Só os agrupamentos até {@link #MAX_K_MAP} vão
 * para o mapa: acima disso as cores dos grupos deixam de ser distinguíveis no gráfico de dispersão.
 */
@Component
public class GenerateProximityMapUsecase implements Usecase<Integer, AnalysisQueries.ProximityMap> {

    static final int MIN_IN_COMMON = 10;
    static final int MAX_K_MAP = 3;
    static final int MAX_K_TESTED = 6;

    private final TermVoteMatrix matrices;

    public GenerateProximityMapUsecase(TermVoteMatrix matrices) {
        this.matrices = matrices;
    }

    @Override
    public AnalysisQueries.ProximityMap execute(Integer term) {
        return calculate(term, load(term));
    }

    /** Leitura do banco (matriz de votos + deputados), separada do cálculo para não segurar conexão durante a CPU. */
    public TermVoteMatrix.AnalysisBase load(int term) {
        return matrices.load(term);
    }

    /** Cálculo puro de CPU (MDS, k-medoides, silhueta) sobre os dados já lidos; não toca no banco. */
    public AnalysisQueries.ProximityMap calculate(int term, TermVoteMatrix.AnalysisBase data) {
        AgreementMatrix matrix = data.matrix();
        int minVotes = Math.max(20, matrix.votingEvents() / 10);
        int[] included = IntStream.range(0, matrix.deputies()).filter(i -> matrix.votes(i) >= minVotes).toArray();
        if (included.length < 3) {
            return new AnalysisQueries.ProximityMap(term, matrix.votingEvents(), 0, 0, 0, 0, List.of(),
                    List.of(), List.of(), 0, List.of());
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
                groupings.add(new AnalysisQueries.Clustering(k, s, groups(matrix, data, included, a, k)));
            }
        }
        int suggestedK = groupings.stream().max(Comparator.comparingDouble(AnalysisQueries.Clustering::silhouette))
                .map(AnalysisQueries.Clustering::k).orElse(0);

        List<AnalysisQueries.Point> points = new ArrayList<>();
        for (int i = 0; i < included.length; i++) {
            int id = matrix.deputyInIndex(included[i]);
            AnalysisQueries.DeputyRef info = data.deputies().get(id);
            int[] groups = new int[labels.size()];
            for (int a = 0; a < labels.size(); a++) groups[a] = labels.get(a)[i];
            points.add(new AnalysisQueries.Point(id, info == null ? null : info.name(),
                    info == null ? null : info.party(), info == null ? null : info.stateCode(),
                    round(r.coordinates()[i][0]), round(r.coordinates()[i][1]), matrix.votes(included[i]),
                    groups));
        }
        return new AnalysisQueries.ProximityMap(term, matrix.votingEvents(), points.size(),
                round(r.explainedVariance()), round(r.variances()[0]), round(r.variances()[1]),
                points, groupings, silhouettes, suggestedK, parties(matrix, data, included));
    }

    private static List<AnalysisQueries.Group> groups(AgreementMatrix matrix, TermVoteMatrix.AnalysisBase data,
                                                       int[] included, KMedoidsClustering.Result a, int k) {
        List<List<Integer>> members = new ArrayList<>();
        for (int g = 0; g < k; g++) members.add(new ArrayList<>());
        for (int i = 0; i < included.length; i++) members.get(a.groups()[i]).add(included[i]);

        List<AnalysisQueries.Group> groups = new ArrayList<>();
        for (int g = 0; g < k; g++) {
            double[] agreement = new double[k];
            for (int h = 0; h < k; h++) agreement[h] = round(averageAgreement(matrix, members.get(g), members.get(h)));
            int medoidId = matrix.deputyInIndex(included[a.medoids()[g]]);
            AnalysisQueries.DeputyRef info = data.deputies().get(medoidId);
            groups.add(new AnalysisQueries.Group(g, members.get(g).size(), medoidId,
                    info == null ? null : info.name(), agreement));
        }
        return groups;
    }

    private static List<AnalysisQueries.PartyAgreement> parties(AgreementMatrix matrix,
                                                                      TermVoteMatrix.AnalysisBase data,
                                                                      int[] included) {
        Map<String, List<Integer>> byParty = new LinkedHashMap<>();
        for (int i : included) {
            AnalysisQueries.DeputyRef info = data.deputies().get(matrix.deputyInIndex(i));
            String party = info == null || info.party() == null ? "Partido não informado" : info.party();
            byParty.computeIfAbsent(party, p -> new ArrayList<>()).add(i);
        }
        return byParty.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .map(e -> new AnalysisQueries.PartyAgreement(e.getKey(), e.getValue().size(),
                        round(averageAgreement(matrix, e.getValue(), e.getValue()))))
                .sorted(Comparator.comparingInt(AnalysisQueries.PartyAgreement::deputies).reversed())
                .toList();
    }

    /** Média da concordância entre pares distintos (um de cada grupo), ignorando pares com poucas votações em comum. */
    private static double averageAgreement(AgreementMatrix matrix, List<Integer> groupA, List<Integer> groupB) {
        double sum = 0;
        int pairs = 0;
        for (int i : groupA) {
            for (int j : groupB) {
                if (i == j) continue;
                double c = matrix.agreement(i, j, MIN_IN_COMMON);
                if (Double.isNaN(c)) continue;
                sum += c;
                pairs++;
            }
        }
        return pairs == 0 ? Double.NaN : sum / pairs;
    }

    private static double round(double v) {
        return Double.isNaN(v) ? v : Math.round(v * 10_000) / 10_000.0;
    }
}
