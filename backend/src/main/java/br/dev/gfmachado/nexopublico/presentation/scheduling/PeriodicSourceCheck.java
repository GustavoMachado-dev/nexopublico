package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.SourceService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Checks the Chamber every 5 minutes (two lightweight calls). Enabled by default, including in development:
 * it is what feeds the source status notice.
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
