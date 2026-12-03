package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries.BinaryVote;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Voting agreement between every pair of deputies, using bitsets.
 *
 * Each deputy becomes two bit vectors over the voting events: "voted Sim" and "voted Não". For a pair:
 *   in common = popcount((yesA | noA) & (yesB | noB))
 *   agreed    = popcount(yesA & yesB) + popcount(noA & noB)
 * A legislative term (~600 deputies × ~1,800 voting events) fits in under 300 KB, and the ~180 thousand pairs
 * are compared in milliseconds, without querying the database.
 */
public final class AgreementMatrix {

    /** Index → deputy id. */
    private final int[] deputies;

    /** Id → index : map of deputy IDs to indices. Defined by the tuple <deputyId, index>. */
    private final Map<Integer, Integer> index;

    /** Bit vectors for each deputy's "voted Sim" history. Defined by the pair (deputy, voting_event). */
    private final long[][] yes;
    
    /** Bit vectors for each deputy's "voted Não" history. Defined by the pair (deputy, voting_event). */
    private final long[][] no;

    /** Number of voting events in the term. */
    private final int votingEvents;

    private AgreementMatrix(int[] deputies, long[][] yes, long[][] no, int votingEvents) {
        this.deputies = deputies;
        this.yes = yes;
        this.no = no;
        this.votingEvents = votingEvents;
        this.index = new HashMap<>();
        for (int i = 0; i < deputies.length; i++) index.put(deputies[i], i);
    }

    public static AgreementMatrix from(List<BinaryVote> binaryVotes) {
        int[] deps = binaryVotes.stream().mapToInt(BinaryVote::deputyId).distinct().sorted().toArray();
        int[] votes = new TreeSet<>(binaryVotes.stream().map(BinaryVote::votingEventId).toList()).stream()
                .mapToInt(Integer::intValue).toArray();
        Map<Integer, Integer> iDep = new HashMap<>();
        for (int i = 0; i < deps.length; i++) iDep.put(deps[i], i);
        Map<Integer, Integer> iVote = new HashMap<>();
        for (int i = 0; i < votes.length; i++) iVote.put(votes[i], i);

        int words = (votes.length + 63) / 64;
        long[][] yes = new long[deps.length][words];
        long[][] no = new long[deps.length][words];
        for (BinaryVote v : binaryVotes) {
            int d = iDep.get(v.deputyId());
            int b = iVote.get(v.votingEventId());
            long[][] target = v.yes() ? yes : no;
            target[d][b >>> 6] |= 1L << (b & 63);
        }
        return new AgreementMatrix(deps, yes, no, votes.length);
    }

    public int deputies() { return deputies.length; }
    public int votingEvents()  { return votingEvents; }
    public int deputyInIndex(int i) { return deputies[i]; }
    public Integer indexOf(int deputyId) { return index.get(deputyId); }

    /** Voting events (Sim or Não) of the deputy at the index. */
    public int votes(int i) {
        int n = 0;
        for (int w = 0; w < yes[i].length; w++) n += Long.bitCount(yes[i][w] | no[i][w]);
        return n;
    }

    public int inCommon(int a, int b) {
        int n = 0;
        for (int w = 0; w < yes[a].length; w++) {
            n += Long.bitCount((yes[a][w] | no[a][w]) & (yes[b][w] | no[b][w]));
        }
        return n;
    }

    public int agreed(int a, int b) {
        int n = 0;
        for (int w = 0; w < yes[a].length; w++) {
            n += Long.bitCount(yes[a][w] & yes[b][w]) + Long.bitCount(no[a][w] & no[b][w]);
        }
        return n;
    }

    /** Agreement from 0 to 1, or NaN with fewer than {@code minInCommon} voting events in common. */
    public double agreement(int a, int b, int minInCommon) {
        int common = inCommon(a, b);
        return common < minInCommon ? Double.NaN : (double) agreed(a, b) / common;
    }

    /**
     * Distance matrix (1 − agreement) between the given indexes. Pairs without enough voting events in
     * common get the mean distance of the other pairs.
     */
    public double[][] distances(int[] indexes, int minInCommon) {
        int n = indexes.length;
        double[][] d = new double[n][n];
        double sum = 0;
        int knownCount = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double c = agreement(indexes[i], indexes[j], minInCommon);
                d[i][j] = d[j][i] = Double.isNaN(c) ? Double.NaN : 1 - c;
                if (!Double.isNaN(c)) {
                    sum += 1 - c;
                    knownCount++;
                }
            }
        }
        double mean = knownCount == 0 ? 0.5 : sum / knownCount;
        for (double[] line : d) {
            for (int j = 0; j < n; j++) if (Double.isNaN(line[j])) line[j] = mean;
        }
        return d;
    }

    @Override
    public String toString() {
        /** Size in bytes: each word is a long (8 bytes) in each of the two vectors. */
        return "MatrizConcordancia[" + deputies.length + " deputados × " + votingEvents + " votações, "
                + Arrays.stream(yes)
                    .mapToInt(l -> l.length)
                .sum() * 16 + " bytes]";
    }
}
