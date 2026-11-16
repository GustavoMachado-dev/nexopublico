package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;

import java.util.List;
import java.util.Optional;

/** Record of published files ({@code controle.exportacao}): the current one for each dataset and year. */
public interface DatasetExportRecordPort {

    /** Registers the file as the current one for the dataset and year (the previous one stops being current). */
    void register(DatasetExport export);

    List<DatasetExport> allCurrent();

    Optional<DatasetExport> current(ExportDataset dataset, int year);
}
