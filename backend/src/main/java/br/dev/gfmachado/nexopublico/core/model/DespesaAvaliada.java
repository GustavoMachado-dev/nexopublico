package br.dev.gfmachado.nexopublico.core.model;

/**
 * Lançamento com a avaliação em relação ao padrão da categoria.
 * "Acima do padrão" não indica irregularidade: só que o valor é atípico para a categoria no ano.
 */
public record DespesaAvaliada(Despesa despesa, boolean acimaDoPadrao) {}
