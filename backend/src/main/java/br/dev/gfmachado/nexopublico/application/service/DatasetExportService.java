package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DownloadBaseResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.export.OpenDatasetExportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.export.GenerateDatasetExportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.export.ListDatasetExportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.export.RepairDatasetExportsUsecase;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Downloadable database: file generation (called by SynchronizationService at the end of the data
 * loads, inside their lock), catalog and opening for download.
 */
@Service
public class DatasetExportService {

    private final GenerateDatasetExportsUsecase generate;
    private final ListDatasetExportsUsecase list;
    private final OpenDatasetExportUsecase open;
    private final RepairDatasetExportsUsecase repair;

    /** Receives the generation, catalog, download and repair use cases of the files. */
    public DatasetExportService(
        GenerateDatasetExportsUsecase generate,
        ListDatasetExportsUsecase list,
        OpenDatasetExportUsecase open,
        RepairDatasetExportsUsecase repair
    ) {
        this.generate = generate;
        this.list = list;
        this.open = open;
        this.repair = repair;
    }

    /**
     * Regenerates registered files missing from disk. Called by SynchronizationService, under the
     * data load lock.
     */
    public List<DatasetExport> repair() {
        return repair.execute(null);
    }

    /**
     * No own transaction: each dataset reads in a read-only transaction and records in another (see
     * adapters).
     */
    public List<DatasetExport> generate(int year, Set<ExportDataset> datasets) {
        return generate.execute(new GenerateDatasetExportsUsecase.Input(year, datasets));
    }

    /** Catalog of the downloadable database, read-only. */
    @Transactional(readOnly = true, timeout = 10)
    public List<DownloadBaseResultDTO> catalog() {
        return list.execute(null);
    }

    /** Current file of a dataset and year, for download. */
    @Transactional(timeout = 5)
    public OpenDatasetExportUsecase.DataFile open(OpenDatasetExportUsecase.Input input) {
        return open.execute(input);
    }
}
