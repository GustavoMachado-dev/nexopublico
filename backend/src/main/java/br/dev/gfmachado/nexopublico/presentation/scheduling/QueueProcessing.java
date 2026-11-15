package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Processa a fila sob demanda a cada 15 s (lotes pequenos, para respeitar a API da Câmara) e apaga os pedidos
 * antigos uma vez por dia. Ligado por padrão: sem ele, uma proposição pedida e ainda não carregada nunca chegaria.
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

    /** Uma vez por dia, apaga os pedidos resolvidos há mais de {@value #DIAS_GUARDADOS} dias. */
    @Scheduled(cron = "0 15 4 * * *", zone = "America/Sao_Paulo")
    public void clear() {
        synchronization.clearQueue(RETAINED_DAYS);
    }
}
