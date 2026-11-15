package br.dev.gfmachado.nexopublico.core.model;

/**
 * Distribuição dos valores de uma categoria de despesa num ano, só lançamentos positivos.
 * Valores em centavos.
 *
 * @param mad Desvio absoluto mediano: mediana de |valor - mediana|.
 * @param p90 Percentil 90.
 */
public record CategoryStatistics(int expenseKindId, int entries, long median, long mad, long p90) {}
