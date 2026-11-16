package br.dev.gfmachado.nexopublico.core.model;

/** Party as it comes from the Chamber. The acronym is not unique over time; {@code chamberId} is. */
public record Party(int chamberId, String acronym, String name) {}
