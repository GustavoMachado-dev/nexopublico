package br.dev.gfmachado.nexopublico.presentation.agendamento;

import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Processa a fila sob demanda a cada 15 s (lotes pequenos, para respeitar a API da Câmara). Ligado por
 * padrão: sem ele, uma proposição pedida e ainda não carregada nunca chegaria.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.fila.habilitada", havingValue = "true", matchIfMissing = true)
public class ProcessamentoFila {

    static final int LOTE = 5;

    private final SincronizacaoService sincronizacao;

    public ProcessamentoFila(SincronizacaoService sincronizacao) {
        this.sincronizacao = sincronizacao;
    }

    @Scheduled(fixedDelayString = "${nexopublico.fila.intervalo:15s}", initialDelayString = "30s")
    public void processar() {
        sincronizacao.processarFila(LOTE);
    }
}
