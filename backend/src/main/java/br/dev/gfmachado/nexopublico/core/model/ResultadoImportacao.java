package br.dev.gfmachado.nexopublico.core.model;

/**
 * @param linhasLidas    Linhas de dados do arquivo (sem o cabeçalho).
 * @param linhasGravadas Linhas inseridas ou atualizadas na tabela principal do recurso.
 */
public record ResultadoImportacao(int linhasLidas, int linhasGravadas) {}
