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
 * DataFile atual de um conjunto e ano, para download. Um download novo (sem Range, ou com Range a partir do byte
 * zero) gasta uma da cota do cliente ({@link DownloadsPerClient}) e conta em acessos a arquivos; a continuação
 * de um download interrompido e a revalidação (If-None-Match) não gastam.
 */
@Component
public class OpenDatasetExportUsecase implements Usecase<OpenDatasetExportUsecase.Input, OpenDatasetExportUsecase.DataFile> {

    /** @param newValue Se é o início de um download (ver acima). */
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
        // Registro sem arquivo no disco (volume perdido ou limpo): 404, sem gastar a cota; o reparo o gera de novo.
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
