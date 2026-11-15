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
 * Base para download: geração dos arquivos (chamada por SynchronizationService ao fim das cargas, dentro da trava
 * delas), catálogo e abertura para download.
 */
@Service
public class DatasetExportService {

    private final GenerateDatasetExportsUsecase generate;
    private final ListDatasetExportsUsecase list;
    private final OpenDatasetExportUsecase open;
    private final RepairDatasetExportsUsecase repair;

    public DatasetExportService(GenerateDatasetExportsUsecase generate, ListDatasetExportsUsecase list, OpenDatasetExportUsecase open,
                             RepairDatasetExportsUsecase repair) {
        this.generate = generate;
        this.list = list;
        this.open = open;
        this.repair = repair;
    }

    /** Gera de novo os arquivos registrados que faltam no disco. Chamado por SynchronizationService, na trava das cargas. */
    public List<DatasetExport> repair() {
        return repair.execute(null);
    }

    /** Sem transação própria: cada conjunto lê numa transação somente leitura e registra noutra (ver adapters). */
    public List<DatasetExport> generate(int ano, Set<ExportDataset> conjuntos) {
        return generate.execute(new GenerateDatasetExportsUsecase.Input(ano, conjuntos));
    }

    @Transactional(readOnly = true, timeout = 10)
    public List<DownloadBaseResultDTO> catalog() {
        return list.execute(null);
    }

    @Transactional(timeout = 5)
    public OpenDatasetExportUsecase.DataFile open(OpenDatasetExportUsecase.Input pedido) {
        return open.execute(pedido);
    }
}
