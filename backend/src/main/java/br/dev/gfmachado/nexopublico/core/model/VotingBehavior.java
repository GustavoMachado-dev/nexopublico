package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * Result of the voting behavior calculation for a period.
 *
 * @param deputies          Party loyalty and government alignment counts per deputy (Plenary only).
 * @param scores           Vote tally of each party in each roll-call voting event, with the guidance it received.
 * @param plenaryVotes      Votes counted in the Plenary (except "Artigo 17").
 * @param votesWithCaucus    Of those, how many had the party's caucus identified.
 */
public record VotingBehavior(
        List<Deputy> deputies,
        List<PartyVoteTally> scores,
        int plenaryVotes,
        int votesWithCaucus
) {

    /** Counts, not percentages: summing periods stays correct. */
    public record Deputy(int deputyId, int withPartyGuidance, int loyalToParty,
                           int withGovernmentGuidance, int governmentAligned) {}

    /** @param guidance Guidance received by the party (its own, its federation's or its bloc's); may be null. */
    public record PartyVoteTally(int votingEventId, int partyId, int yes, int no, int abstention, int obstruction,
                                String guidance) {}
}
