package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * Result do cálculo de comportamento nas votações de um período.
 *
 * @param deputies          Contagens de fidelidade e alinhamento por deputado (só Plenário).
 * @param scores           VoteTally de cada partido em cada votação nominal, com a orientação que recebeu.
 * @param plenaryVotes      Votos considerados no Plenário (exceto "Artigo 17").
 * @param votesWithCaucus    Desses, quantos tiveram a bancada do partido identificada.
 */
public record VotingBehavior(
        List<Deputy> deputies,
        List<PartyVoteTally> scores,
        int plenaryVotes,
        int votesWithCaucus
) {

    /** Contagens, não percentuais: somar períodos continua correto. */
    public record Deputy(int deputyId, int withPartyGuidance, int loyalToParty,
                           int withGovernmentGuidance, int governmentAligned) {}

    /** @param guidance Orientação recebida pelo partido (própria, da federação ou do bloco); pode ser null. */
    public record PartyVoteTally(int votingEventId, int partyId, int yes, int no, int abstention, int obstruction,
                                String guidance) {}
}
