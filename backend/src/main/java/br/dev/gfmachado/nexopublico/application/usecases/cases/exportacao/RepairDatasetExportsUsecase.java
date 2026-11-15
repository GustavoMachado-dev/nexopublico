package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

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
 * Gera de novo os arquivos registrados como atuais que não estão no disco (volume perdido, limpo ou trocado). Sem
 * isto, o registro continuaria apontando para um arquivo inexistente até a próxima carga que mudasse aquele ano.
 *
 * @return os arquivos gerados de novo.
 */
@Component
public class RepairDatasetExportsUsecase implements Usecase<Void, List<DatasetExport>> {

    private final DatasetExportRecordPort registro;
    private final ExportStoragePort armazenamento;
    private final GenerateDatasetExportsUsecase gerar;

    public RepairDatasetExportsUsecase(DatasetExportRecordPort registro, ExportStoragePort armazenamento,
                                     GenerateDatasetExportsUsecase gerar) {
        this.registro = registro;
        this.armazenamento = armazenamento;
        this.gerar = gerar;
    }

    @Override
    public List<DatasetExport> executar(Void entrada) {
        Map<Integer, Set<ExportDataset>> faltando = registro.atuais().stream()
                .filter(e -> !armazenamento.existe(e.arquivo()))
                .collect(Collectors.groupingBy(DatasetExport::ano, TreeMap::new,
                        Collectors.mapping(DatasetExport::conjunto, Collectors.toSet())));
        return faltando.entrySet().stream()
                .flatMap(a -> gerar.executar(new GenerateDatasetExportsUsecase.Input(a.getKey(), a.getValue())).stream())
                .toList();
    }
}
