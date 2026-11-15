package br.dev.gfmachado.nexopublico.core.model;

/** Total gasto numa categoria de despesa. Valor em centavos. */
public record CategorySpending(int tipoDespesaId, String categoria, long totalLiquido, int lancamentos) {}
