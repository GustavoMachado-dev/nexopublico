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
 * Checks, shortly after startup and every 6 h, whether the recorded downloadable dataset files are on disk, and
 * regenerates the missing ones (volume lost, wiped or replaced). Enabled by default.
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
            if (!generatedExports.isEmpty()) log.warn("Downloadable dataset: {} files were missing from disk and were regenerated", generatedExports.size());
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.info("Downloadable dataset repair postponed: a data load is in progress");
        }
    }
}
