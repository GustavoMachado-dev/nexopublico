package br.dev.gfmachado.nexopublico.core.model;

/**
 * Expense entry with its assessment against the category baseline.
 * "Above normal" does not indicate irregularity: only that the amount is atypical for the category in the year.
 */
public record AssessedExpense(Expense expense, boolean aboveNormal) {}
