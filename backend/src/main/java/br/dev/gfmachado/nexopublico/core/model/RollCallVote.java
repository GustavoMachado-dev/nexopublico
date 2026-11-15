package br.dev.gfmachado.nexopublico.core.model;

/**
 * Vote individual numa votação nominal.
 *
 * @param partidoId     Party do deputado na data do voto (id interno); pode ser null.
 * @param siglaPartido  Sigla desse partido.
 * @param option         "Sim", "Não", "Abstenção", "Obstrução" ou "Artigo 17".
 * @param plenary      A votação foi no Plenário (base de presença, fidelidade e alinhamento).
 */
public record RollCallVote(int votacaoId, int deputadoId, Integer partidoId, String siglaPartido, String option,
                          boolean plenary) {}
