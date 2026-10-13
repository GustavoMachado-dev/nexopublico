package br.dev.gfmachado.nexopublico.core.model;

/**
 * Voto individual numa votação nominal.
 *
 * @param partidoId     Partido do deputado na data do voto (id interno); pode ser null.
 * @param siglaPartido  Sigla desse partido.
 * @param opcao         "Sim", "Não", "Abstenção", "Obstrução" ou "Artigo 17".
 * @param plenario      A votação foi no Plenário (base de presença, fidelidade e alinhamento).
 */
public record VotoNominal(int votacaoId, int deputadoId, Integer partidoId, String siglaPartido, String opcao,
                          boolean plenario) {}
