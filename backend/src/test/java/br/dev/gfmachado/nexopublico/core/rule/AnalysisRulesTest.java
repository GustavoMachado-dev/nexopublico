package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries.BinaryVote;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AnalysisRulesTest {

    @Test
    void agreementByBitsets() {
        // 70 voting events (crosses the 64-bit boundary of a long)
        List<BinaryVote> votes = new ArrayList<>();
        for (int v = 0; v < 70; v++) {
            votes.add(new BinaryVote(1, v, true));
            // agrees with 1 on half of them
            votes.add(new BinaryVote(2, v, v < 35));
            // votes only on the even ones
            if (v % 2 == 0) votes.add(new BinaryVote(3, v, true));
        }
        AgreementMatrix m = AgreementMatrix.from(votes);
        int a = m.indexOf(1), b = m.indexOf(2), c = m.indexOf(3);

        assertThat(m.votingEvents()).isEqualTo(70);
        assertThat(m.votes(c)).isEqualTo(35);
        assertThat(m.inCommon(a, b)).isEqualTo(70);
        assertThat(m.agreement(a, b, 1)).isEqualTo(0.5);
        assertThat(m.inCommon(a, c)).isEqualTo(35);
        assertThat(m.agreement(a, c, 1)).isEqualTo(1.0);
        assertThat(m.agreement(a, c, 36)).isNaN();
    }

    @Test
    void scalingRebuildsDistancesOfPlanePoints() {
        double[][] points = {{0, 0}, {3, 0}, {0, 4}, {3, 4}, {1.5, 2}};
        int n = points.length;
        double[][] d = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                d[i][j] = Math.hypot(points[i][0] - points[j][0], points[i][1] - points[j][1]);

        MultidimensionalScaling.Result r = MultidimensionalScaling.classic(d, 2);

        assertThat(r.explainedVariance()).isCloseTo(1.0, within(1e-6));
        // the side of 4 varies more than the side of 3: the first axis takes most of it, and both add up to the total
        assertThat(r.variances()[0]).isGreaterThan(r.variances()[1]);
        assertThat(r.variances()[0] + r.variances()[1]).isCloseTo(1.0, within(1e-6));
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                double[] p = r.coordinates()[i], q = r.coordinates()[j];
                assertThat(Math.hypot(p[0] - q[0], p[1] - q[1])).isCloseTo(d[i][j], within(1e-6));
            }
    }

    @Test
    void medoidsSeparateTwoBlocksAndPreferCorrectK() {
        // 6 points in two distant blocks (0..2 near 0; 3..5 near 10) and a smaller block (6, 7) near 20
        double[] x = {0, 0.5, 1, 10, 10.5, 11, 20, 20.5};
        int n = x.length;
        double[][] d = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) d[i][j] = Math.abs(x[i] - x[j]);

        KMedoidsClustering.Result three = KMedoidsClustering.group(d, 3);
        int[] g = three.groups();
        assertThat(g[0]).isEqualTo(g[1]).isEqualTo(g[2]);
        assertThat(g[3]).isEqualTo(g[4]).isEqualTo(g[5]);
        // the smallest block gets the last index
        assertThat(g[6]).isEqualTo(g[7]).isEqualTo(2);
        assertThat(g[0]).isNotEqualTo(g[3]);
        // the centers of the blocks of 3
        assertThat(three.medoids()).contains(1, 4);

        double s2 = KMedoidsClustering.silhouette(d, KMedoidsClustering.group(d, 2).groups(), 2);
        double s3 = KMedoidsClustering.silhouette(d, g, 3);
        assertThat(s3).isGreaterThan(s2).isGreaterThan(0.9);
    }

    @Test
    void jaccardAndRice() {
        assertThat(SortedIdSets.intersectionSize(new int[]{1, 2, 3, 5}, new int[]{2, 3, 4, 5})).isEqualTo(3);
        assertThat(SortedIdSets.jaccard(new int[]{1, 2, 3, 5}, new int[]{2, 3, 4, 5})).isEqualTo(0.6);
        assertThat(VotingCohesion.rice(90, 10)).isEqualTo(0.8);
        assertThat(VotingCohesion.rice(50, 50)).isEqualTo(0.0);
        assertThat(VotingCohesion.rice(0, 0)).isNull();
    }
}
