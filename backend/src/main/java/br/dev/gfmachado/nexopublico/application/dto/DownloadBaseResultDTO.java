package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;

import java.util.List;

/**
 * One dataset of the downloadable database.
 *
 * @param files   Current files, one per year.
 * @param origins Source data loads of these files (Chamber file, date, SHA-256).
 */
public record DownloadBaseResultDTO(ExportDataset dataset, DatasetExportPort.Dictionary dictionary,
                                    List<DatasetExport> files, List<ReferenceQueries.LatestDataLoad> origins) {}
