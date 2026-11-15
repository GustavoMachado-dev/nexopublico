package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Coluna de um conjunto da base para download, como no dicionário de dados.
 *
 * @param kind Kind do Table Schema (Frictionless): integer, number, string, date, datetime ou boolean.
 */
public record ExportField(@JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("descricao") String description) {}
