package br.dev.gfmachado.nexopublico.core.model;

/** Total spending in an expense category. Amount in cents. */
public record CategorySpending(int expenseKindId, String category, long netTotal, int entries) {}
