package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;

/**
 * Confere, pouco depois de subir e a cada 6 h, se os arquivos da base para download registrados estão no disco, e
 * gera de novo os que faltam (volume perdido, limpo ou trocado). Ligado por padrão.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.exportacao.reparo", havingValue = "true", matchIfMissing = true)
public class DatasetExportRepair {

    private static final Logger log = LoggerFactory.getLogger(DatasetExportRepair.class);

    private final SynchronizationService synchronization;

    public DatasetExportRepair(SynchronizationService synchronization) {
        this.synchronization = synchronization;
    }

    @Scheduled(initialDelayString = "30s", fixedDelayString = "6h")
    public void repair() {
        try {
            List<DatasetExport> generatedExports = synchronization.repairExports();
            if (!generatedExports.isEmpty()) log.warn("Base para download: {} arquivos faltavam no disco e foram gerados de novo", generatedExports.size());
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.info("Reparo da base para download adiado: há uma carga em andamento");
        }
    }
}
