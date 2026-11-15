package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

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
 * Catálogo da base para download: cada conjunto com o dicionário, os arquivos atuais e as cargas de origem. Só
 * entram arquivos que estão no disco: um registro sem arquivo (volume perdido ou limpo) não vira link quebrado;
 * RepairDatasetExportsUsecase o gera de novo.
 */
@Component
public class ListDatasetExportsUsecase implements Usecase<Void, List<DownloadBaseResultDTO>> {

    private final DatasetExportRecordPort registro;
    private final DatasetExportPort exportacao;
    private final ExportStoragePort armazenamento;

    public ListDatasetExportsUsecase(DatasetExportRecordPort registro, DatasetExportPort exportacao,
                                    ExportStoragePort armazenamento) {
        this.registro = registro;
        this.exportacao = exportacao;
        this.armazenamento = armazenamento;
    }

    @Override
    public List<DownloadBaseResultDTO> executar(Void entrada) {
        Map<ExportDataset, List<DatasetExport>> porConjunto =
                registro.atuais().stream().filter(e -> armazenamento.existe(e.arquivo()))
                        .collect(Collectors.groupingBy(DatasetExport::conjunto));
        return Arrays.stream(ExportDataset.values())
                .map(c -> {
                    List<DatasetExport> arquivos = porConjunto.getOrDefault(c, List.of());
                    List<Integer> cargas = arquivos.stream().flatMap(a -> a.cargas().stream()).distinct().sorted().toList();
                    return new DownloadBaseResultDTO(c, exportacao.dicionario(c), arquivos, exportacao.origens(cargas));
                })
                .toList();
    }
}
