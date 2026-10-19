package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * @param linhasLidas    Linhas de dados do arquivo (sem o cabeçalho).
 * @param linhasGravadas Linhas inseridas ou atualizadas na tabela principal do recurso.
 * @param colunas        Cabeçalho recebido, na ordem do arquivo.
 * @param aviso          Diferença do cabeçalho que não impediu a carga (ex.: colunas novas), ou null.
 */
public record ResultadoImportacao(int linhasLidas, int linhasGravadas, List<String> colunas, String aviso) {}
