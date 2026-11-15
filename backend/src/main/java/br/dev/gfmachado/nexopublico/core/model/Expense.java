package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Lançamento da cota parlamentar, como é consultado. Valores em centavos.
 * Valores negativos são estornos (ex.: passagem cancelada).
 */
public record Expense(
        long      id,
        int       ano,
        int       mes,
        LocalDate dataDocumento,
        int       tipoDespesaId,
        String    categoria,
        String    fornecedor,
        String    cnpjCpf,
        String    numDocumento,
        long      valorDocumento,
        long      valorGlosa,
        long      valorLiquido,
        String    urlDocumento
) {}
