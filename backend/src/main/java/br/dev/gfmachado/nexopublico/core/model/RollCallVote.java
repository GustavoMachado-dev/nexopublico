package br.dev.gfmachado.nexopublico.core.model;

/**
 * Individual vote in a roll-call voting event.
 *
 * @param partyId     Deputy's party on the date of the vote (internal id); may be null.
 * @param partyAcronym  Acronym of that party.
 * @param option         "Sim", "Não", "Abstenção", "Obstrução" or "Artigo 17".
 * @param plenary      The voting event took place in the Plenary (basis for attendance, party loyalty and
 *                     government alignment).
 */
public record RollCallVote(int votingEventId, int deputyId, Integer partyId, String partyAcronym, String option,
                          boolean plenary) {}
