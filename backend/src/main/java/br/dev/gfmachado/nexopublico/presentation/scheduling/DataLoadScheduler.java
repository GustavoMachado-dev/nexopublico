package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.rule.ChamberCalendar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Inbound adapter for the automatic data loads (the clock's equivalent of a controller).
 * Enabled only with nexopublico.agendamento.habilitado=true, so it does not download data in development.
 *
 *   daily  (05:30): files for the current year, which the Chamber regenerates overnight; in January, also the
 *                   previous year, which still receives December data (core/rule/ChamberCalendar). Unchanged files
 *                   are skipped.
 *   weekly (Sunday 04:00): reference data (deputies, history, legislative bodies, parliamentary fronts) of the
 *                   legislative term in progress.
 *
 * A job that finds another data load running (the data repair can hold the lock for hours) waits for it up to
 * {@link #LOCK_WAIT} instead of skipping until its next run.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.agendamento.habilitado", havingValue = "true")
public class DataLoadScheduler {
    private static final Logger log = LoggerFactory.getLogger(DataLoadScheduler.class);

    /** Longest wait for a data load in progress; well below a day, so a job never runs into its next run. */
    static final Duration LOCK_WAIT = Duration.ofHours(3);

    private final SynchronizationService synchronization;
    private final Clock clock;
    public DataLoadScheduler(SynchronizationService synchronization, Clock clock) {
        this.synchronization = synchronization;
        this.clock = clock;
    }

    @Scheduled(cron = "${nexopublico.agendamento.diario:0 30 5 * * *}", zone = ChamberCalendar.ZONE)
    public void daily() {
        for (int year : ChamberCalendar.yearsToRefresh(ChamberCalendar.today(clock))) {
            execute("ano " + year, () -> synchronization.loadYear(year, false));
        }
    }

    @Scheduled(cron = "${nexopublico.agendamento.semanal:0 0 4 * * SUN}", zone = ChamberCalendar.ZONE)
    public void weekly() {
        int term = ChamberCalendar.term(ChamberCalendar.today(clock));
        execute("cadastros", () -> synchronization.loadRegistries(term, false));
    }

    private void execute(String jobName, Supplier<List<DataLoadResultDTO>> load) {
        try {
            List<DataLoadResultDTO> results = synchronization.waitingForLock(LOCK_WAIT, load);
            long failures = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.FAILED).count();
            long completedCount = results.stream().filter(r -> r.situation() == DataLoadResultDTO.Situation.COMPLETED).count();
            log.info("Scheduled data load ({}): {} steps, {} with new data, {} failures", jobName, results.size(),
                    completedCount, failures);
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.warn(
                "Scheduled data load ({}) skipped: another data load was still in progress after {}",
                jobName,
                LOCK_WAIT
            );
        } catch (RuntimeException e) {
            log.error("Scheduled data load ({}) failed", jobName, e);
        }
    }
}
