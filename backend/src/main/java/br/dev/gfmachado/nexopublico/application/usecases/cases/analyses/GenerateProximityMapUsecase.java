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
    public AnalysisQueries.ProximityMap execute(Integer legislatura) {
        return calculate(legislatura, load(legislatura));
    }

    /** Leitura do banco (matriz de votos + deputados), separada do cálculo para não segurar conexão durante a CPU. */
    public TermVoteMatrix.AnalysisBase load(int legislatura) {
        return matrices.load(legislatura);
    }

    /** Cálculo puro de CPU (MDS, k-medoides, silhueta) sobre os dados já lidos; não toca no banco. */
    public AnalysisQueries.ProximityMap calculate(int legislatura, TermVoteMatrix.AnalysisBase dados) {
        AgreementMatrix matrix = dados.matrix();
        int minVotes = Math.max(20, matrix.votacoes() / 10);
        int[] included = IntStream.range(0, matrix.deputados()).filter(i -> matrix.votos(i) >= minVotes).toArray();
        if (included.length < 3) {
            return new AnalysisQueries.ProximityMap(legislatura, matrix.votacoes(), 0, 0, 0, 0, List.of(),
                    List.of(), List.of(), 0, List.of());
        }

        double[][] d = matrix.distances(included, MIN_IN_COMMON);
        MultidimensionalScaling.Result r = MultidimensionalScaling.classic(d, 2);

        List<AnalysisQueries.Silhouette> silhuetas = new ArrayList<>();
        List<AnalysisQueries.Clustering> agrupamentos = new ArrayList<>();
        List<int[]> labels = new ArrayList<>();
        int maxK = Math.min(MAX_K_TESTED, included.length - 1);
        for (int k = 2; k <= maxK; k++) {
            KMedoidsClustering.Result a = KMedoidsClustering.group(d, k);
            double s = round(KMedoidsClustering.silhueta(d, a.grupos(), k));
            silhuetas.add(new AnalysisQueries.Silhouette(k, s));
            if (k <= MAX_K_MAP) {
                labels.add(a.grupos());
                agrupamentos.add(new AnalysisQueries.Clustering(k, s, grupos(matrix, dados, included, a, k)));
            }
        }
        int kSugerido = agrupamentos.stream().max(Comparator.comparingDouble(AnalysisQueries.Clustering::silhueta))
                .map(AnalysisQueries.Clustering::k).orElse(0);

        List<AnalysisQueries.Point> pontos = new ArrayList<>();
        for (int i = 0; i < included.length; i++) {
            int id = matrix.deputyInIndex(included[i]);
            AnalysisQueries.DeputyRef info = dados.deputados().get(id);
            int[] grupos = new int[labels.size()];
            for (int a = 0; a < labels.size(); a++) grupos[a] = labels.get(a)[i];
            pontos.add(new AnalysisQueries.Point(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    round(r.coordinates()[i][0]), round(r.coordinates()[i][1]), matrix.votos(included[i]),
                    grupos));
        }
        return new AnalysisQueries.ProximityMap(legislatura, matrix.votacoes(), pontos.size(),
                round(r.varianciaExplicada()), round(r.variances()[0]), round(r.variances()[1]),
                pontos, agrupamentos, silhuetas, kSugerido, partidos(matrix, dados, included));
    }

    private static List<AnalysisQueries.Group> grupos(AgreementMatrix matrix, TermVoteMatrix.AnalysisBase dados,
                                                       int[] included, KMedoidsClustering.Result a, int k) {
        List<List<Integer>> membros = new ArrayList<>();
        for (int g = 0; g < k; g++) membros.add(new ArrayList<>());
        for (int i = 0; i < included.length; i++) membros.get(a.grupos()[i]).add(included[i]);

        List<AnalysisQueries.Group> grupos = new ArrayList<>();
        for (int g = 0; g < k; g++) {
            double[] concordancia = new double[k];
            for (int h = 0; h < k; h++) concordancia[h] = round(averageAgreement(matrix, membros.get(g), membros.get(h)));
            int medoideId = matrix.deputyInIndex(included[a.medoids()[g]]);
            AnalysisQueries.DeputyRef info = dados.deputados().get(medoideId);
            grupos.add(new AnalysisQueries.Group(g, membros.get(g).size(), medoideId,
                    info == null ? null : info.nome(), concordancia));
        }
        return grupos;
    }

    private static List<AnalysisQueries.PartyAgreement> partidos(AgreementMatrix matrix,
                                                                      TermVoteMatrix.AnalysisBase dados,
                                                                      int[] included) {
        Map<String, List<Integer>> porPartido = new LinkedHashMap<>();
        for (int i : included) {
            AnalysisQueries.DeputyRef info = dados.deputados().get(matrix.deputyInIndex(i));
            String partido = info == null || info.partido() == null ? "Partido não informado" : info.partido();
            porPartido.computeIfAbsent(partido, p -> new ArrayList<>()).add(i);
        }
        return porPartido.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .map(e -> new AnalysisQueries.PartyAgreement(e.getKey(), e.getValue().size(),
                        round(averageAgreement(matrix, e.getValue(), e.getValue()))))
                .sorted(Comparator.comparingInt(AnalysisQueries.PartyAgreement::deputados).reversed())
                .toList();
    }

    /** Média da concordância entre pares distintos (um de cada grupo), ignorando pares com poucas votações em comum. */
    private static double averageAgreement(AgreementMatrix matrix, List<Integer> groupA, List<Integer> groupB) {
        double sum = 0;
        int pairs = 0;
        for (int i : groupA) {
            for (int j : groupB) {
                if (i == j) continue;
                double c = matrix.concordancia(i, j, MIN_IN_COMMON);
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
