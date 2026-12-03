package br.dev.gfmachado.nexopublico.application.usecases.cases.export;

import br.dev.gfmachado.nexopublico.application.dto.DownloadBaseResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Catalog of the downloadable database: each dataset with its dictionary, current files and
 * source data loads. Only files that are on disk are included: a record with no file (lost or
 * wiped volume) does not become a broken link; RepairDatasetExportsUsecase regenerates it.
 */
@Component
public class ListDatasetExportsUsecase implements Usecase<Void, List<DownloadBaseResultDTO>> {

    private final DatasetExportRecordPort registryEntry;
    private final DatasetExportPort export;
    private final ExportStoragePort storage;

    /** Receives the export records, the dataset export queries and the file storage. */
    public ListDatasetExportsUsecase(
        DatasetExportRecordPort registryEntry,
        DatasetExportPort export,
        ExportStoragePort storage
    ) {
        this.registryEntry = registryEntry;
        this.export = export;
        this.storage = storage;
    }

    /** Lists every dataset, in the order of {@link ExportDataset}, even the ones with no file. */
    @Override
    public List<DownloadBaseResultDTO> execute(Void entry) {
        Map<ExportDataset, List<DatasetExport>> byDataset = (registryEntry.allCurrent()
            .stream()
            .filter(e -> storage.exists(e.file()))
            .collect(Collectors.groupingBy(DatasetExport::dataset))
        );

        return (
            Arrays.stream(ExportDataset.values())
            .map(c -> {
                List<DatasetExport> files = byDataset.getOrDefault(c, List.of());

                List<Integer> loads = (files
                    .stream()
                    .flatMap(a -> a.loads().stream())
                    .distinct()
                    .sorted()
                    .toList()
                );

                return new DownloadBaseResultDTO(
                    c,
                    export.dictionary(c),
                    files,
                    export.origins(loads)
                );
            })
            .toList()
        );
    }
}
