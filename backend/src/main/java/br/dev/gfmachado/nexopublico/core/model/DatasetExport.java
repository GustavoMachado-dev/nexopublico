package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * A published database file available for download ({@code controle.exportacao}).
 *
 * @param file Name of the file in the export directory.
 * @param rows  Data rows, excluding the header.
 * @param bytes   Size of the compressed file.
 * @param sha256  SHA-256 of the compressed file (the one that is downloaded), in hexadecimal.
 * @param loads  Source data loads ({@code controle.carga}) of the file's data.
 */
public record DatasetExport(ExportDataset dataset, int year, String file, long rows, long bytes, String sha256,
                         List<Integer> loads, OffsetDateTime generatedAt) {}
