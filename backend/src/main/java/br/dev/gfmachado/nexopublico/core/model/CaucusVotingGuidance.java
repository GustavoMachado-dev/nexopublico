package br.dev.gfmachado.nexopublico.core.model;

/**
 * @param acronym  Party, federação, bloco ou liderança ("Governo", "Maioria"...), como a Câmara publica.
 * @param option  "Sim", "Não", "Obstrução", "Liberado"...
 */
public record CaucusVotingGuidance(int votingEventId, String acronym, String option) {}
