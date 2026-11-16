package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Processes the on-demand queue every 15 s (small batches, to respect the Chamber API) and deletes old requests
 * once a day. Enabled by default: without it, a requested legislative proposal not yet loaded would never arrive.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.fila.habilitada", havingValue = "true", matchIfMissing = true)
public class QueueProcessing {

    static final int BATCH = 5;
    static final int RETAINED_DAYS = 30;

    private final SynchronizationService synchronization;

    public QueueProcessing(SynchronizationService synchronization) {
        this.synchronization = synchronization;
    }

    @Scheduled(fixedDelayString = "${nexopublico.fila.intervalo:15s}", initialDelayString = "30s")
    public void process() {
        synchronization.processQueue(BATCH);
    }

    /** Once a day, deletes the requests resolved more than {@value #RETAINED_DAYS} days ago. */
    @Scheduled(cron = "0 15 4 * * *", zone = "America/Sao_Paulo")
    public void clear() {
        synchronization.clearQueue(RETAINED_DAYS);
    }
}
