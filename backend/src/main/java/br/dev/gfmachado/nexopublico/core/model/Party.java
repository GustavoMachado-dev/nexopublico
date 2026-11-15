package br.dev.gfmachado.nexopublico.core.model;

/** Party como vem da Câmara. A sigla não é única no tempo; o idCamara é. */
public record Party(int chamberId, String acronym, String name) {}
