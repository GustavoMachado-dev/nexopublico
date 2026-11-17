package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Allowance (CEAP) expense entry, as it is queried. Amounts in cents.
 * Negative amounts are reversals (e.g. a cancelled ticket).
 */
public record Expense(
        long      id,
        int       year,
        int       month,
        LocalDate documentDate,
        int       expenseKindId,
        String    category,
        String    supplier,
        String    cnpjCpf,
        String    documentNumber,
        long      documentAmount,
        long      disallowedAmount,
        long      netAmount,
        String    documentUrl
) {}
