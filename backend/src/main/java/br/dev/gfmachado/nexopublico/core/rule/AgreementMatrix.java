package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries.BinaryVote;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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

        /** Map each deputy ID to its index in the array. */
        this.index = IntStream.range(0, deputies.length)
            .boxed()
        .collect(Collectors.toMap(i -> deputies[i], i -> i));
    }

    public static AgreementMatrix from(List<BinaryVote> binaryVotes) {
        /** Differentiate deputies by their IDs and put it into an array. */
        int[] deps = binaryVotes.stream()
            .mapToInt(BinaryVote::deputyId)
            .distinct()
            .sorted()
        .toArray();

        /** Build an array of unique voting events using a TreeSet. */
        int[] votes = new TreeSet<>(binaryVotes.stream()
            .map(BinaryVote::votingEventId)
            .toList()
        ).stream()
        .mapToInt(Integer::intValue)
        .toArray();

        /** Map each deputy ID to its row in the bit vectors. */
        Map<Integer, Integer> iDep = IntStream.range(0, deps.length)
            .boxed()
        .collect(Collectors.toMap(i -> deps[i], i -> i));
        
        /** Map each voting event ID to its bit position in the vectors. */
        Map<Integer, Integer> iVote = (IntStream.range(0, votes.length)
            .boxed()
            .collect(Collectors.toMap(i -> votes[i], i -> i))
        );

        /** One bit per voting event, packed into 64-bit words: a "Sim" vector and a "Não" vector per deputy. */
        int words = (votes.length + 63) / 64;
        long[][] yes = new long[deps.length][words];
        long[][] no = new long[deps.length][words];

        /** Set each vote's bit in the deputy's "Sim" or "Não" vector. */
        binaryVotes.forEach(v -> {
            int d = iDep.get(v.deputyId());
            int b = iVote.get(v.votingEventId());
            long[][] target = v.yes() ? yes : no;
            target[d][b >>> 6] |= 1L << (b & 63);
        });

        return new AgreementMatrix(deps, yes, no, votes.length);
    }

    public int deputies() { return deputies.length; }
    public int votingEvents()  { return votingEvents; }
    public int deputyInIndex(int i) { return deputies[i]; }
    public Integer indexOf(int deputyId) { return index.get(deputyId); }

    /** Voting events (Sim or Não) of the deputy at the index. */
    public int votes(int i) {
        /** Count, word by word, the bits set in either vector. */
        return IntStream.range(0, yes[i].length)
            .map(w -> Long.bitCount(yes[i][w] | no[i][w]))
        .sum();
    }

    public int inCommon(int a, int b) {
        /** Count, word by word, the voting events in which both deputies voted (Sim or Não). */
        return IntStream.range(0, yes[a].length)
            .map(w -> Long.bitCount((yes[a][w] | no[a][w]) & (yes[b][w] | no[b][w])))
        .sum();
    }

    public int agreed(int a, int b) {
        /** Count, word by word, the voting events in which both voted the same: Sim with Sim plus Não with Não. */
        return IntStream.range(0, yes[a].length)
            .map(w -> Long.bitCount(yes[a][w] & yes[b][w]) + Long.bitCount(no[a][w] & no[b][w]))
        .sum();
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

        /** Fill both halves of the matrix with 1 − agreement, or NaN for pairs with too few voting events in common. */
        IntStream.range(0, n)
        .forEach(
            i -> IntStream.range(i + 1, n)
            .forEach(j -> {
                double c = agreement(indexes[i], indexes[j], minInCommon);
                d[i][j] = d[j][i] = Double.isNaN(c) ? Double.NaN : 1 - c;
            })
        );

        /** Collect the known distances from the upper half (the matrix is symmetric). */
        double[] known = IntStream.range(0, n)
            .boxed()
            .flatMapToDouble(
                i -> IntStream.range(i + 1, n)
                .mapToDouble(j -> d[i][j])
            )
            .filter(x -> !Double.isNaN(x))
        .toArray();

        /**
         * Mean of the known distances, or 0.5 when none is known. Summed in order with reduce: sum() uses
         * compensated summation, which could change the last decimal places.
         */
        double mean = known.length == 0 ? 0.5 : Arrays.stream(known).reduce(0, Double::sum) / known.length;

        /** Replace the unknown distances (NaN) with the mean. */
        Arrays.stream(d)
        .forEach(line -> Arrays.setAll(line, j -> Double.isNaN(line[j]) ? mean : line[j]));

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
