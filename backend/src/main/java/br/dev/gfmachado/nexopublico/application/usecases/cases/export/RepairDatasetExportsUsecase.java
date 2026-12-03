package br.dev.gfmachado.nexopublico.application.usecases.cases.export;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Regenerates the files registered as current that are not on disk (lost, wiped or replaced
 * volume). Without this, the record would keep pointing to a nonexistent file until the next data
 * load that changed that year.
 */
@Component
public class RepairDatasetExportsUsecase implements Usecase<Void, List<DatasetExport>> {

    private final DatasetExportRecordPort registryEntry;
    private final ExportStoragePort storage;
    private final GenerateDatasetExportsUsecase generate;

    /** Receives the export records, the file storage and the generation of the files. */
    public RepairDatasetExportsUsecase(
        DatasetExportRecordPort registryEntry,
        ExportStoragePort storage,
        GenerateDatasetExportsUsecase generate
    ) {
        this.registryEntry = registryEntry;
        this.storage = storage;
        this.generate = generate;
    }

    /**
     * Groups the missing files by year, in year order, and generates each year's datasets again.
     *
     * @return the regenerated files
     */
    @Override
    public List<DatasetExport> execute(Void entry) {
        Map<Integer, Set<ExportDataset>> missing = (registryEntry.allCurrent()
            .stream()
            .filter(e -> !storage.exists(e.file()))
            .collect(
                Collectors.groupingBy(
                    DatasetExport::year,
                    TreeMap::new,
                    Collectors.mapping(DatasetExport::dataset, Collectors.toSet())
                )
            )
        );

        return (
            missing.entrySet()
            .stream()
            .flatMap(
                a -> generate.execute(
                    new GenerateDatasetExportsUsecase.Input(a.getKey(), a.getValue())
                )
                .stream()
            )
            .toList()
        );
    }
}
