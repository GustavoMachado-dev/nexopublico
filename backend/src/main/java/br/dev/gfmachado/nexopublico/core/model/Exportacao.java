package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Um arquivo publicado da base para download (controle.exportacao).
 *
 * @param arquivo Nome do arquivo no diretório de exportação.
 * @param linhas  Linhas de dados, sem o cabeçalho.
 * @param bytes   Tamanho do arquivo comprimido.
 * @param sha256  SHA-256 do arquivo comprimido (o que é baixado), em hexadecimal.
 * @param cargas  Cargas de origem (controle.carga) dos dados do arquivo.
 */
public record Exportacao(ConjuntoExportacao conjunto, int ano, String arquivo, long linhas, long bytes, String sha256,
                         List<Integer> cargas, OffsetDateTime geradaEm) {}
