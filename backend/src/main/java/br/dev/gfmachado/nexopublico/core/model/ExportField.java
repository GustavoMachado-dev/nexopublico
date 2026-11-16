package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Column of a downloadable database dataset, as in the data dictionary.
 *
 * @param kind Table Schema (Frictionless) type: integer, number, string, date, datetime or boolean.
 */
public record ExportField(@JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("descricao") String description) {}
