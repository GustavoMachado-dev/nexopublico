package br.dev.gfmachado.nexopublico.application.usecases.cases.export;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Current file of a dataset and year, for download. A new download (no Range, or a Range starting at byte
 * zero) uses one unit of the client's quota ({@link DownloadsPerClient}) and counts as a file access; resuming
 * an interrupted download and revalidation (If-None-Match) do not.
 */
@Component
public class OpenDatasetExportUsecase implements Usecase<OpenDatasetExportUsecase.Input, OpenDatasetExportUsecase.DataFile> {

    /** @param newValue Whether this is the start of a download (see above). */
    public record Input(ExportDataset dataset, int year, String client, boolean newValue, LocalDate day) {}

    public record DataFile(DatasetExport export, Path path) {}

    private final DatasetExportRecordPort registryEntry;
    private final ExportStoragePort storage;
    private final DownloadsPerClient byClient;
    private final FileAccessPort accesses;

    public OpenDatasetExportUsecase(DatasetExportRecordPort registryEntry, ExportStoragePort storage,
                                  DownloadsPerClient byClient, FileAccessPort accesses) {
        this.registryEntry = registryEntry;
        this.storage = storage;
        this.byClient = byClient;
        this.accesses = accesses;
    }

    @Override
    public DataFile execute(Input input) {
        // Record with no file on disk (lost or wiped volume): 404, without using the quota; the repair regenerates it.
        DatasetExport e = registryEntry.current(input.dataset(), input.year())
                .filter(x -> storage.exists(x.file()))
                .orElseThrow(() -> new ResourceNotFoundException("arquivo da base", input.dataset().code() + "/" + input.year()));
        if (input.newValue()) {
            if (!byClient.count(input.client())) {
                throw new LimitExceededException("Este endereço IP atingiu o máximo de " + DownloadsPerClient.MAX_PER_HOUR
                        + " downloads da base por hora. Tente de novo mais tarde.", 3600);
            }
            accesses.register(input.day(), "download", input.dataset().code());
        }
        return new DataFile(e, storage.path(e.file()));
    }
}
