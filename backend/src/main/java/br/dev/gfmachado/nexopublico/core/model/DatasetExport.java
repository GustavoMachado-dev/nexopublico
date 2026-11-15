package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Um arquivo publicado da base para download (controle.exportacao).
 *
 * @param file Nome do arquivo no diretório de exportação.
 * @param rows  Linhas de dados, sem o cabeçalho.
 * @param bytes   Tamanho do arquivo comprimido.
 * @param sha256  SHA-256 do arquivo comprimido (o que é baixado), em hexadecimal.
 * @param loads  Cargas de origem (controle.carga) dos dados do arquivo.
 */
public record DatasetExport(ExportDataset dataset, int year, String file, long rows, long bytes, String sha256,
                         List<Integer> loads, OffsetDateTime generatedAt) {}
