package br.dev.gfmachado.nexopublico.presentation.agendamento;

import br.dev.gfmachado.nexopublico.application.service.ContasService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.LimparContasUsecase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Retenção dos dados das contas, uma vez por dia às 04:30 (horário de Brasília). Só com as contas ligadas. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class LimpezaContas {

    private static final Logger log = LoggerFactory.getLogger(LimpezaContas.class);

    private final ContasService contas;

    public LimpezaContas(ContasService contas) {
        this.contas = contas;
    }

    @Scheduled(cron = "0 30 4 * * *", zone = "America/Sao_Paulo")
    public void limpar() {
        LimparContasUsecase.Resumo r = contas.limpar();
        log.info("Limpeza das contas: {}", r);
    }
}
