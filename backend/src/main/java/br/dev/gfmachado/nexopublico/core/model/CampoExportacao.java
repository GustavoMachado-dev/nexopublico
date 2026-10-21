package br.dev.gfmachado.nexopublico.core.model;

/**
 * Coluna de um conjunto da base para download, como no dicionário de dados.
 *
 * @param tipo Tipo do Table Schema (Frictionless): integer, number, string, date, datetime ou boolean.
 */
public record CampoExportacao(String nome, String tipo, String descricao) {}
