package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Party loyalty, government alignment and per-party vote tally, in a single pass over the votes.
 *
 *   loyalty   = votes matching the party's guidance ÷ votes where the party's guidance was Sim or Não
 *   alignment = votes matching the Governo guidance ÷ votes where the Governo guidance was Sim or Não
 *
 * Only Plenary voting events count toward loyalty and alignment (guidance only exists there). "Artigo 17"
 * (the Speaker of the Chamber, who does not vote) is ignored. The per-party tally uses every roll-call voting event.
 */
public final class VotingBehaviorCalculation {

    static final String GOVERNMENT = "Governo";

    private VotingBehaviorCalculation() {}

    /** Loyalty and alignment counts per deputy and the per-party tally of each voting event, in one pass. */
    public static VotingBehavior calculate(List<RollCallVote> votes, List<CaucusVotingGuidance> guidances) {
        /** Guidance of each caucus in each voting event: voting event → (caucus acronym → option). */
        Map<Integer, Map<String, String>> byVotingEvent = guidances.stream()
        .collect(
            Collectors.groupingBy(
                CaucusVotingGuidance::votingEventId,
                Collectors.toMap(CaucusVotingGuidance::acronym, CaucusVotingGuidance::option, (a, b) -> a)
            )
        );

        /** Per deputy: [partyGuided, loyal, governmentGuided, aligned]. */
        Map<Integer, int[]> deputies = new HashMap<>();

        /** Per key (voting event, party): [yes, no, abst, obstr]. */
        Map<Long, int[]> scores = new HashMap<>();

        /** Guidance received by each (voting event, party). */
        Map<Long, String> scoreGuidance = new HashMap<>();

        /** Caucus resolved for each party and set of caucuses: the same combination repeats across many votes. */
        Map<String, Optional<String>> caucusCache = new HashMap<>();

        int plenaryVotes = 0;
        int votesWithCaucus = 0;

        for (RollCallVote v : votes) {
            /** Caucus that guided the deputy's party in this voting event, and its guidance. */
            Map<String, String> caucuses = byVotingEvent.getOrDefault(v.votingEventId(), Map.of());
            Optional<String> caucus = caucuses.isEmpty() || v.partyAcronym() == null ? Optional.empty()
                    : caucusCache.computeIfAbsent(v.partyAcronym() + "|" + String.join(",", caucuses.keySet()),
                            k -> CaucusResolution.partyCaucus(v.partyAcronym(), caucuses.keySet()));
            String partyGuidanceVote = caucus.map(caucuses::get).orElse(null);

            /** Per-party tally: every roll-call voting event. */
            if (v.partyId() != null) {
                long key = ((long) v.votingEventId() << 32) | v.partyId();
                int[] p = scores.computeIfAbsent(key, k -> new int[4]);
                switch (v.option()) {
                    case "Sim" -> p[0]++;
                    case "Não" -> p[1]++;
                    case "Abstenção" -> p[2]++;
                    case "Obstrução" -> p[3]++;
                    default -> { }
                }
                if (partyGuidanceVote != null) scoreGuidance.putIfAbsent(key, partyGuidanceVote);
            }

            /** Loyalty and alignment: Plenary only, except "Artigo 17". */
            if (!v.plenary() || "Artigo 17".equals(v.option())) continue;
            plenaryVotes++;
            if (caucus.isPresent()) votesWithCaucus++;

            int[] d = deputies.computeIfAbsent(v.deputyId(), k -> new int[4]);
            if (yesOrNo(partyGuidanceVote)) {
                d[0]++;
                if (partyGuidanceVote.equals(v.option())) d[1]++;
            }
            String governmentGuidance = caucuses.get(GOVERNMENT);
            if (yesOrNo(governmentGuidance)) {
                d[2]++;
                if (governmentGuidance.equals(v.option())) d[3]++;
            }
        }

        /** Counts of each deputy. */
        List<VotingBehavior.Deputy> deputyList = deputies.entrySet().stream()
            .map(
                e -> new VotingBehavior.Deputy(
                    e.getKey(),
                    e.getValue()[0],
                    e.getValue()[1],
                    e.getValue()[2],
                    e.getValue()[3]
                )
            )
        .toList();

        /** Tally of each (voting event, party), with the guidance received: the key splits back into the two ids. */
        List<VotingBehavior.PartyVoteTally> scoreList = scores.entrySet().stream()
            .map(
                e -> new VotingBehavior.PartyVoteTally(
                    (int) (e.getKey() >>> 32),
                    (int) (e.getKey() & 0xFFFFFFFFL),
                    e.getValue()[0],
                    e.getValue()[1],
                    e.getValue()[2],
                    e.getValue()[3],
                    scoreGuidance.get(e.getKey())
                )
            )
        .toList();

        return new VotingBehavior(deputyList, scoreList, plenaryVotes, votesWithCaucus);
    }

    /** Whether the option is Sim or Não (the only ones that count as guidance). */
    private static boolean yesOrNo(String option) {
        return "Sim".equals(option) || "Não".equals(option);
    }
}
