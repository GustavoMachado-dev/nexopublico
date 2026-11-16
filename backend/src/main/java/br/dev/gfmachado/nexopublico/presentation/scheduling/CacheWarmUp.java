package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.AnalysisService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import br.dev.gfmachado.nexopublico.presentation.mapping.DefaultPeriods;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Cache pre-warming (B1): right after boot, in the background, recomputes the heavy analyses of the default
 * views — proximity map of the current legislative term and outlier lab of the current year — so that the first
 * visitor neither pays for the cold computation nor gets a 503 because the {@link AnalysisService} slot is taken.
 *
 * Since it goes through the {@code @Cacheable} methods, the result stays warm for everyone. It runs on its own
 * daemon thread, so as not to delay the boot, and each warm-up is isolated: an empty database or a failure in one
 * blocks neither the other nor the boot.
 *
 * Can be turned off with {@code nexopublico.aquecimento.habilitado} (on by default; off in tests, so it does not
 * compete for the semaphore slot with scenarios such as the busy-service one).
 */
@Component
@ConditionalOnProperty(name = "nexopublico.aquecimento.habilitado", havingValue = "true", matchIfMissing = true)
public class CacheWarmUp {

    private static final Logger log = LoggerFactory.getLogger(CacheWarmUp.class);

    private final AnalysisService analyses;
    private final ReferencesService references;
    private final DefaultPeriods defaults;

    public CacheWarmUp(AnalysisService analyses, ReferencesService references, DefaultPeriods defaults) {
        this.analyses = analyses;
        this.references = references;
        this.defaults = defaults;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        Thread t = new Thread(this::warmUp, "aquecimento-caches");
        t.setDaemon(true);
        t.start();
    }

    private void warmUp() {
        long start = System.nanoTime();
        warmUp("mapa de proximidade", () -> analyses.proximityMap(references.currentTerm()));
        warmUp("laboratório de outliers", () -> analyses.outliers(defaults.expensesYear(), null, OutlierDetection.Criterion.DEFAULT));
        // bottlenecks uses the endpoint's defaults: proceedings year, default types (empty list) and minimum 20.
        warmUp("gargalos da tramitação", () -> analyses.bottlenecks(defaults.proceedingsYear(), List.of(), 20));
        log.info("Cache warm-up completed in {} ms", (System.nanoTime() - start) / 1_000_000);
    }

    private void warmUp(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            // Database still empty (boot without data) or any failure: must not block the boot or the other warm-up.
            log.info("Warm-up of {} not completed now: {}", what, e.toString());
        }
    }
}
