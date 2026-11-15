package br.dev.gfmachado.nexopublico.core.model;

/**
 * Identificação mínima de um deputado.
 *
 * @param id               Id interno.
 * @param chamberId         Id na API da Câmara (é o id exposto na API pública).
 * @param parliamentaryName  Nome parlamentar.
 */
public record DeputySummary(int id, int chamberId, String parliamentaryName) {}
