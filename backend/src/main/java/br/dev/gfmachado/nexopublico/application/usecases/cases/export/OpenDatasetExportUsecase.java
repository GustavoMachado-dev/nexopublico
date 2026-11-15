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
    public record Input(ExportDataset conjunto, int ano, String client, boolean newValue, LocalDate dia) {}

    public record DataFile(DatasetExport exportacao, Path caminho) {}

    private final DatasetExportRecordPort registro;
    private final ExportStoragePort storage;
    private final DownloadsPerClient byClient;
    private final FileAccessPort accesses;

    public OpenDatasetExportUsecase(DatasetExportRecordPort registro, ExportStoragePort storage,
                                  DownloadsPerClient byClient, FileAccessPort accesses) {
        this.registro = registro;
        this.storage = storage;
        this.byClient = byClient;
        this.accesses = accesses;
    }

    @Override
    public DataFile execute(Input pedido) {
        // Registro sem arquivo no disco (volume perdido ou limpo): 404, sem gastar a cota; o reparo o gera de novo.
        DatasetExport e = registro.atual(pedido.conjunto(), pedido.ano())
                .filter(x -> storage.exists(x.arquivo()))
                .orElseThrow(() -> new ResourceNotFoundException("arquivo da base", pedido.conjunto().codigo() + "/" + pedido.ano()));
        if (pedido.newValue()) {
            if (!byClient.count(pedido.client())) {
                throw new LimitExceededException("Este endereço IP atingiu o máximo de " + DownloadsPerClient.MAX_PER_HOUR
                        + " downloads da base por hora. Tente de novo mais tarde.", 3600);
            }
            accesses.register(pedido.dia(), "download", pedido.conjunto().codigo());
        }
        return new DataFile(e, storage.caminho(e.arquivo()));
    }
}
