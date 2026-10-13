package br.dev.gfmachado.nexopublico.core.model;

/** Partido como vem da Câmara. A sigla não é única no tempo; o idCamara é. */
public record Partido(int idCamara, String sigla, String nome) {}
