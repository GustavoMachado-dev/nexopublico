package br.dev.gfmachado.nexopublico.presentation.agendamento;

import br.dev.gfmachado.nexopublico.application.service.AnalisesService;
import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;
import br.dev.gfmachado.nexopublico.presentation.mapping.PeriodosPadrao;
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
 * primeiro visitante não pague o cálculo frio nem receba 503 por vaga de {@link AnalisesService} ocupada.
 *
 * Como passa pelos {@code @Cacheable}, o resultado fica quente para todos. Roda num thread daemon próprio, para
 * não atrasar o boot, e cada aquecimento é isolado: base vazia ou falha de um não impede o outro nem o boot.
 *
 * Desligável por {@code nexopublico.aquecimento.habilitado} (padrão ligado; fica desligado nos testes, para não
 * concorrer pela vaga do semáforo com cenários como o de serviço ocupado).
 */
@Component
@ConditionalOnProperty(name = "nexopublico.aquecimento.habilitado", havingValue = "true", matchIfMissing = true)
public class AquecimentoCaches {

    private static final Logger log = LoggerFactory.getLogger(AquecimentoCaches.class);

    private final AnalisesService analises;
    private final ReferenciasService referencias;
    private final PeriodosPadrao padrao;

    public AquecimentoCaches(AnalisesService analises, ReferenciasService referencias, PeriodosPadrao padrao) {
        this.analises = analises;
        this.referencias = referencias;
        this.padrao = padrao;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void aoSubir() {
        Thread t = new Thread(this::aquecer, "aquecimento-caches");
        t.setDaemon(true);
        t.start();
    }

    private void aquecer() {
        long inicio = System.nanoTime();
        aquecer("mapa de proximidade", () -> analises.mapaProximidade(referencias.legislaturaAtual()));
        aquecer("laboratório de outliers", () -> analises.outliers(padrao.anoDespesas(), null, DeteccaoOutliers.Criterio.PADRAO));
        // gargalos usa os mesmos padrões do endpoint: ano de tramitações, tipos padrão (lista vazia) e mínimo 20.
        aquecer("gargalos da tramitação", () -> analises.gargalos(padrao.anoTramitacoes(), List.of(), 20));
        log.info("Aquecimento de caches concluído em {} ms", (System.nanoTime() - inicio) / 1_000_000);
    }

    private void aquecer(String oQue, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            // Base ainda vazia (boot sem dados) ou qualquer falha: não deve impedir o boot nem o outro aquecimento.
            log.info("Aquecimento de {} não concluído agora: {}", oQue, e.toString());
        }
    }
}
