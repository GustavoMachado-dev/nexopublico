package br.dev.gfmachado.nexopublico.core.model;

/**
 * @param acronym  Party, federation, bloc or leadership ("Governo", "Maioria"...), as the Chamber publishes it.
 * @param option  "Sim", "Não", "Obstrução", "Liberado"...
 */
public record CaucusVotingGuidance(int votingEventId, String acronym, String option) {}
