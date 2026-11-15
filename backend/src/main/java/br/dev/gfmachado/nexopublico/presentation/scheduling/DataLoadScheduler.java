package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;

/**
 * Adaptador de entrada das cargas automáticas (o equivalente do controller para o relógio).
 * Ligado só com nexopublico.agendamento.habilitado=true, para não baixar dados em ambiente de desenvolvimento.
 *
 *   diário  (05:30): arquivos do ano corrente, que a Câmara regenera de madrugada; em janeiro, também o
 *                    ano anterior, que ainda recebe dados de dezembro. Arquivos sem mudança são pulados.
 *                    Depois dele, com as contas ligadas, os alertas por e-mail (C2): enviados só ao fim da carga,
 *                    para que uma votação não vire alerta antes de os votos dela chegarem.
 *   semanal (domingo 04:00): cadastros (deputados, histórico, órgãos, frentes).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.agendamento.habilitado", havingValue = "true")
public class DataLoadScheduler {
    private static final Logger log = LoggerFactory.getLogger(DataLoadScheduler.class);

    private final SynchronizationService synchronization;
    private final ReferencesService references;
    private final AlertsService alerts;
    private final boolean accounts;

    public DataLoadScheduler(SynchronizationService synchronization, ReferencesService references, AlertsService alerts,
                             @Value("${nexopublico.contas.habilitado:false}") boolean accounts) {
        this.synchronization = synchronization;
        this.references = references;
        this.alerts = alerts;
        this.accounts = accounts;
    }

    @Scheduled(cron = "${nexopublico.agendamento.diario:0 30 5 * * *}", zone = "America/Sao_Paulo")
    public void daily() {
        LocalDate today = Dates.today();
        if (today.getMonth() == Month.JANUARY) execute("ano " + (today.getYear() - 1),
                () -> synchronization.loadYear(today.getYear() - 1, false));
        execute("ano " + today.getYear(), () -> synchronization.loadYear(today.getYear(), false));
        if (accounts) sendAlerts(today);
    }

    private void sendAlerts(LocalDate today) {
        try {
            log.info("Alertas por e-mail: {}", alerts.send(today));
        } catch (RuntimeException e) {
            log.error("Alertas por e-mail falharam", e);
        }
    }

    @Scheduled(cron = "${nexopublico.agendamento.semanal:0 0 4 * * SUN}", zone = "America/Sao_Paulo")
    public void weekly() {
        execute("cadastros", () -> synchronization.loadRegistries(references.currentTerm(), false));
    }

    private void execute(String jobName, java.util.function.Supplier<List<DataLoadResultDTO>> load) {
        try {
            List<DataLoadResultDTO> results = load.get();
            long failures = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.FALHOU).count();
            long completedCount = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.CONCLUIDA).count();
            log.info("Carga agendada ({}): {} etapas, {} com dados novos, {} falhas", jobName, results.size(),
                    completedCount, failures);
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.warn("Carga agendada ({}) pulada: já havia uma carga em andamento", jobName);
        } catch (RuntimeException e) {
            log.error("Carga agendada ({}) falhou", jobName, e);
        }
    }
}
