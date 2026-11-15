package br.dev.gfmachado.nexopublico.core.model;

/**
 * @param sigla  Party, federação, bloco ou liderança ("Governo", "Maioria"...), como a Câmara publica.
 * @param option  "Sim", "Não", "Obstrução", "Liberado"...
 */
public record CaucusVotingGuidance(int votacaoId, String sigla, String option) {}
