package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Lançamento da cota parlamentar, como é consultado. Valores em centavos.
 * Valores negativos são estornos (ex.: passagem cancelada).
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
        String    numDocumento,
        long      documentAmount,
        long      disallowedAmount,
        long      netAmount,
        String    documentUrl
) {}
