package br.dev.gfmachado.nexopublico.core.model;

/** Total gasto numa categoria de despesa. Valor em centavos. */
public record CategorySpending(int expenseKindId, String categoria, long totalLiquido, int lancamentos) {}
