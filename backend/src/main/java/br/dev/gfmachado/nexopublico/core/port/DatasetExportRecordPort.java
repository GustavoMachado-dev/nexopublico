package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;

import java.util.List;
import java.util.Optional;

/** Registro dos arquivos publicados (controle.exportacao): o atual de cada conjunto e ano. */
public interface DatasetExportRecordPort {

    /** Registra o arquivo como o atual do conjunto e ano (o anterior deixa de ser o atual). */
    void registrar(DatasetExport exportacao);

    List<DatasetExport> atuais();

    Optional<DatasetExport> atual(ExportDataset conjunto, int ano);
}
