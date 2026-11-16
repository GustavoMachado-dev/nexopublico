package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.util.List;

/** Query models for parties within a legislative term. */
public final class PartyQueries {

    private PartyQueries() {}

    /**
     * @param caucus             Deputies in office whose most recent record is in the party.
     * @param averageCohesion         Mean Rice index over the Plenary roll-call voting events (0 to 1).
     * @param comparedVotingEvents  Voting events in which both the party and {@code Governo} gave Sim or Não guidance.
     * @param alignedWithGovernment    Of those, how many had the same guidance.
     * @param totalSpending          Allowance (CEAP) spending of the deputies while in the party (cents).
     * @param deputiesWithSpending   Deputies with spending under the party in the legislative term.
     */
    public record Listing(int id, String acronym, String name, int caucus, Double averageCohesion,
                           int comparedVotingEvents, int alignedWithGovernment, long totalSpending, int deputiesWithSpending) {}

    public record Member(int deputyId, String name, String stateCode, String situation) {}

    public record Migration(int deputyId, String name, String otherParty, LocalDate date) {}

    public record CaucusMonth(LocalDate month, int deputies) {}

    public record Detail(Listing summary, Integer electoralNumber, String logoUrl, int term,
                          List<Member> members, List<Migration> arrivals, List<Migration> departures,
                          List<CaucusMonth> caucusOverTime) {}
}
