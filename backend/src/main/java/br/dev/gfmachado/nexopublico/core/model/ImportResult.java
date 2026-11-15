package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * @param rowsRead    Linhas de dados do arquivo (sem o cabeçalho).
 * @param rowsWritten Linhas inseridas ou atualizadas na tabela principal do recurso.
 * @param columns        Cabeçalho recebido, na ordem do arquivo.
 * @param warning          Diferença do cabeçalho que não impediu a carga (ex.: colunas novas), ou null.
 */
public record ImportResult(int rowsRead, int rowsWritten, List<String> columns, String warning) {}
