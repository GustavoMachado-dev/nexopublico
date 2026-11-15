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
 * Pré-aquecimento de caches (B1): logo após o boot, em segundo plano, recalcula as análises pesadas das views
 * padrão — mapa de proximidade da legislatura atual e laboratório de outliers do ano corrente — para que o
 * primeiro visitante não pague o cálculo frio nem receba 503 por vaga de {@link AnalysisService} ocupada.
 *
 * Como passa pelos {@code @Cacheable}, o resultado fica quente para todos. Roda num thread daemon próprio, para
 * não atrasar o boot, e cada aquecimento é isolado: base vazia ou falha de um não impede o outro nem o boot.
 *
 * Desligável por {@code nexopublico.aquecimento.habilitado} (padrão ligado; fica desligado nos testes, para não
 * concorrer pela vaga do semáforo com cenários como o de serviço ocupado).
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
        long inicio = System.nanoTime();
        warmUp("mapa de proximidade", () -> analyses.proximityMap(references.legislaturaAtual()));
        warmUp("laboratório de outliers", () -> analyses.outliers(defaults.anoDespesas(), null, OutlierDetection.Criterion.DEFAULT));
        // gargalos usa os mesmos padrões do endpoint: ano de tramitações, tipos padrão (lista vazia) e mínimo 20.
        warmUp("gargalos da tramitação", () -> analyses.bottlenecks(defaults.anoTramitacoes(), List.of(), 20));
        log.info("Aquecimento de caches concluído em {} ms", (System.nanoTime() - inicio) / 1_000_000);
    }

    private void warmUp(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            // Base ainda vazia (boot sem dados) ou qualquer falha: não deve impedir o boot nem o outro aquecimento.
            log.info("Aquecimento de {} não concluído agora: {}", what, e.toString());
        }
    }
}
