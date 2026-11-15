package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.SourceService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Verifica a Câmara a cada 5 minutos (duas chamadas leves). Ligado por padrão, inclusive em desenvolvimento:
 * é o que alimenta o aviso de situação da fonte.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.verificacao.habilitada", havingValue = "true", matchIfMissing = true)
public class PeriodicSourceCheck {

    private final SourceService source;

    public PeriodicSourceCheck(SourceService source) {
        this.source = source;
    }

    @Scheduled(fixedDelayString = "${nexopublico.verificacao.intervalo:5m}", initialDelayString = "20s")
    public void verify() {
        source.verify();
    }
}
