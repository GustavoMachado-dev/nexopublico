package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DownloadBaseResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.OpenDatasetExportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.GenerateDatasetExportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.ListDatasetExportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.RepairDatasetExportsUsecase;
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

    private final GenerateDatasetExportsUsecase gerar;
    private final ListDatasetExportsUsecase listar;
    private final OpenDatasetExportUsecase abrir;
    private final RepairDatasetExportsUsecase reparar;

    public DatasetExportService(GenerateDatasetExportsUsecase gerar, ListDatasetExportsUsecase listar, OpenDatasetExportUsecase abrir,
                             RepairDatasetExportsUsecase reparar) {
        this.gerar = gerar;
        this.listar = listar;
        this.abrir = abrir;
        this.reparar = reparar;
    }

    /** Gera de novo os arquivos registrados que faltam no disco. Chamado por SynchronizationService, na trava das cargas. */
    public List<DatasetExport> reparar() {
        return reparar.executar(null);
    }

    /** Sem transação própria: cada conjunto lê numa transação somente leitura e registra noutra (ver adapters). */
    public List<DatasetExport> gerar(int ano, Set<ExportDataset> conjuntos) {
        return gerar.executar(new GenerateDatasetExportsUsecase.Input(ano, conjuntos));
    }

    @Transactional(readOnly = true, timeout = 10)
    public List<DownloadBaseResultDTO> catalogo() {
        return listar.executar(null);
    }

    @Transactional(timeout = 5)
    public OpenDatasetExportUsecase.DataFile abrir(OpenDatasetExportUsecase.Input pedido) {
        return abrir.executar(pedido);
    }
}
