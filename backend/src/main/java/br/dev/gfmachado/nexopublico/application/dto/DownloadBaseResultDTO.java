package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;

import java.util.List;

/**
 * Um conjunto da base para download.
 *
 * @param arquivos Arquivos atuais, um por ano.
 * @param origens  Cargas de origem desses arquivos (arquivo da Câmara, data, SHA-256).
 */
public record DownloadBaseResultDTO(ExportDataset conjunto, DatasetExportPort.Dictionary dicionario,
                                    List<DatasetExport> arquivos, List<ReferenceQueries.LatestDataLoad> origens) {}
