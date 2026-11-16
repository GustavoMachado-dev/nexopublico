package br.dev.gfmachado.nexopublico.core.model;

/**
 * Minimal identification of a deputy.
 *
 * @param id               Internal id.
 * @param chamberId         Id in the Chamber API (the id exposed in the public API).
 * @param parliamentaryName  Parliamentary name.
 */
public record DeputySummary(int id, int chamberId, String parliamentaryName) {}
