package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de votações. O id da votação é o da Câmara (texto, ex.: "2313792-92"). */
public final class VotingEventQueries {

    private VotingEventQueries() {}

    /**
     * @param body      Sigla do órgão (ex.: "PLEN").
     * @param narrow  Só nominais decididas por até 10% dos votos Sim + Não.
     * @param proposal Id da proposição (objeto ou afetada).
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
