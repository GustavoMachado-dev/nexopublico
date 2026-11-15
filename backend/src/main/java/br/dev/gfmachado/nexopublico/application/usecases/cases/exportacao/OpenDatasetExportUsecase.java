package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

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

    /** @param novo Se é o início de um download (ver acima). */
    public record Input(ExportDataset conjunto, int ano, String cliente, boolean novo, LocalDate dia) {}

    public record DataFile(DatasetExport exportacao, Path caminho) {}

    private final DatasetExportRecordPort registro;
    private final ExportStoragePort armazenamento;
    private final DownloadsPerClient porCliente;
    private final FileAccessPort acessos;

    public OpenDatasetExportUsecase(DatasetExportRecordPort registro, ExportStoragePort armazenamento,
                                  DownloadsPerClient porCliente, FileAccessPort acessos) {
        this.registro = registro;
        this.armazenamento = armazenamento;
        this.porCliente = porCliente;
        this.acessos = acessos;
    }

    @Override
    public DataFile executar(Input pedido) {
        // Registro sem arquivo no disco (volume perdido ou limpo): 404, sem gastar a cota; o reparo o gera de novo.
        DatasetExport e = registro.atual(pedido.conjunto(), pedido.ano())
                .filter(x -> armazenamento.existe(x.arquivo()))
                .orElseThrow(() -> new ResourceNotFoundException("arquivo da base", pedido.conjunto().codigo() + "/" + pedido.ano()));
        if (pedido.novo()) {
            if (!porCliente.contar(pedido.cliente())) {
                throw new LimitExceededException("Este endereço IP atingiu o máximo de " + DownloadsPerClient.MAXIMO_POR_HORA
                        + " downloads da base por hora. Tente de novo mais tarde.", 3600);
            }
            acessos.registrar(pedido.dia(), "download", pedido.conjunto().codigo());
        }
        return new DataFile(e, armazenamento.caminho(e.arquivo()));
    }
}
