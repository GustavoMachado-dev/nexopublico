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
 * Inbound adapter for the automatic data loads (the clock's equivalent of a controller).
 * Enabled only with nexopublico.agendamento.habilitado=true, so it does not download data in development.
 *
 *   daily  (05:30): files for the current year, which the Chamber regenerates overnight; in January, also the
 *                   previous year, which still receives December data. Unchanged files are skipped.
 *                   After it, when accounts are enabled, the e-mail alerts (C2): sent only at the end of the
 *                   data load, so that a voting event does not become an alert before its votes arrive.
 *   weekly (Sunday 04:00): reference data (deputies, history, legislative bodies, parliamentary fronts).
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
            log.info("E-mail alerts: {}", alerts.send(today));
        } catch (RuntimeException e) {
            log.error("E-mail alerts failed", e);
        }
    }

    @Scheduled(cron = "${nexopublico.agendamento.semanal:0 0 4 * * SUN}", zone = "America/Sao_Paulo")
    public void weekly() {
        execute("cadastros", () -> synchronization.loadRegistries(references.currentTerm(), false));
    }

    private void execute(String jobName, java.util.function.Supplier<List<DataLoadResultDTO>> load) {
        try {
            List<DataLoadResultDTO> results = load.get();
            long failures = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.FAILED).count();
            long completedCount = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.COMPLETED).count();
            log.info("Scheduled data load ({}): {} steps, {} with new data, {} failures", jobName, results.size(),
                    completedCount, failures);
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.warn("Scheduled data load ({}) skipped: a data load was already in progress", jobName);
        } catch (RuntimeException e) {
            log.error("Scheduled data load ({}) failed", jobName, e);
        }
    }
}
