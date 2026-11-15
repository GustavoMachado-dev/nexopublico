package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;

import java.util.List;

/**
 * Um conjunto da base para download.
 *
 * @param files Arquivos atuais, um por ano.
 * @param origins  Cargas de origem desses arquivos (arquivo da Câmara, data, SHA-256).
 */
public record DownloadBaseResultDTO(ExportDataset dataset, DatasetExportPort.Dictionary dictionary,
                                    List<DatasetExport> files, List<ReferenceQueries.LatestDataLoad> origins) {}
