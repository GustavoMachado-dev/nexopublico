package br.dev.gfmachado.nexopublico.core.model;

/**
 * @param sigla  Partido, federação, bloco ou liderança ("Governo", "Maioria"...), como a Câmara publica.
 * @param opcao  "Sim", "Não", "Obstrução", "Liberado"...
 */
public record OrientacaoBancada(int votacaoId, String sigla, String opcao) {}
