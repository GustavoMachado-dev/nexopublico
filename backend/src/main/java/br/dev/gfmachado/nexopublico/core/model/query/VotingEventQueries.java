package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Voting event query models. The voting event id is the Chamber's (text, e.g. "2313792-92"). */
public final class VotingEventQueries {

    private VotingEventQueries() {}

    /**
     * @param body      Acronym of the legislative body (e.g. "PLEN").
     * @param narrow  Only roll-call voting events decided by up to 10% of the Sim + Não votes.
     * @param proposal Id of the legislative proposal (subject or affected).
     */
    public record Filter(LocalDate start, LocalDate end, String body, VotingOutcome result, Boolean nominal,
                         boolean narrow, Integer proposal, String search, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(String id, LocalDate date, String body, String description, Refs.LegislativeProposalRef proposal,
                           Boolean approved, Integer yes, Integer no, Integer others, boolean nominal) {}

    public record VotingGuidance(String caucus, String guidance) {}

    public record PartyVoteTally(String acronym, int yes, int no, int abstention, int obstruction, String guidance) {}

    public record IndividualVote(int deputyId, String name, String party, String stateCode, String vote) {}

    public record Detail(String id, LocalDate date, LocalDateTime registryEntry, Refs.LegislativeBodyRef body, Integer eventId,
                          String description, Boolean approved, Integer yes, Integer no, Integer others,
                          boolean nominal, Refs.LegislativeProposalRef obj, List<Refs.LegislativeProposalRef> affected,
                          List<VotingGuidance> guidances, List<PartyVoteTally> parties, List<IndividualVote> votes) {}
}
