package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.port.DataLoadMetricsPort;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.rule.ChamberCalendar;
import br.dev.gfmachado.nexopublico.core.rule.DataCoverage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Automatic repair of the data: shortly after startup and every few minutes, checks which legislative terms and
 * years the database should have and does not (core/rule/DataCoverage) and loads one of them, reference data first
 * and then the years, newest first. A new server, a lost volume or a partial restore rebuilds itself without anyone
 * triggering data loads; when nothing is missing, each round is one read of the data load record.
 *
 * An item that keeps failing (a Chamber outage, a file not published yet or rejected) waits longer after each
 * failure: {@link #RETRY}, then twice that, up to {@link #MAX_WAIT}. Each attempt downloads the files again and
 * clears the caches, so a lasting failure must not repeat every hour. Each failed attempt (the load threw or a step
 * failed) is also counted in the metrics (DataLoadMetricsPort), so a lasting failure shows without reading the logs.
 * Enabled with the automatic data loads (nexopublico.agendamento.habilitado), so it does not download data in
 * development.
 *
 * Thread safety: the maps are only touched by repair(), which never overlaps itself (fixed delay: each round starts
 * after the previous one ended), even when the scheduler pool runs other jobs alongside it.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.agendamento.habilitado", havingValue = "true")
public class DataRepair {

    private static final Logger log = LoggerFactory.getLogger(DataRepair.class);

    /** Wait after the first failed attempt of an item; it doubles after each further failure. */
    static final Duration RETRY = Duration.ofHours(1);

    /** Longest wait between two attempts of the same item. */
    static final Duration MAX_WAIT = Duration.ofHours(24);

    /** Cap on the doublings of {@link #RETRY}; it only keeps the shift small, {@link #MAX_WAIT} caps the wait first. */
    static final int MAX_DOUBLINGS = 5;

    /** Attempt at which an item still missing is logged as an error, once: 1 + 2 + 4 hours after the first one. */
    static final int ALERT_ATTEMPT = 4;

    private final SynchronizationService synchronization;

    /** Counter of the failed attempts. */
    private final DataLoadMetricsPort metrics;

    /** Source of today's date and of the attempt times. */
    private final Clock clock;

    /** Earliest next attempt of each item ("legislatura 57", "ano 2019") that was already tried. */
    private final Map<String, Instant> nextAttempt = new HashMap<>();

    /** Attempts of each item so far, for the growing wait. */
    private final Map<String, Integer> tries = new HashMap<>();

    /** Uses the synchronization service to find and load what is missing, and the metrics to count failures. */
    public DataRepair(SynchronizationService synchronization, DataLoadMetricsPort metrics, Clock clock) {
        this.synchronization = synchronization;
        this.metrics = metrics;
        this.clock = clock;
    }

    /** Loads the first missing item whose wait is over; one item per round. */
    @Scheduled(initialDelayString = "60s", fixedDelayString = "${nexopublico.reparo.intervalo:2m}")
    public void repair() {
        DataCoverage.Gap gap = synchronization.missingData(ChamberCalendar.today(clock));
        if (gap.isEmpty()) return;

        Instant now = clock.instant();

        // Reference data first: the annual files refer to its terms, deputies and bodies.
        for (int term : gap.terms()) {
            boolean usedUp = attempt(
                DataLoadQueue.Kind.REFERENCE_DATA,
                "legislatura " + term,
                now,
                () -> synchronization.loadRegistries(term, false)
            );

            if (usedUp) return;
        }
        for (int year : gap.years()) {
            boolean usedUp = attempt(
                DataLoadQueue.Kind.YEAR,
                "ano " + year,
                now,
                () -> synchronization.loadYear(year, false)
            );

            if (usedUp) return;
        }
    }

    /**
     * Loads the item unless its wait is not over. Whether it worked shows in the next round: a loaded item is no
     * longer missing, and one still missing waits {@link #RETRY} times 2^(attempts - 1), up to {@link #MAX_WAIT}.
     *
     * @param kind kind of data load of the item, for the failure counter
     * @return whether this round is used up (the item ran, failed or found another data load in progress)
     */
    private boolean attempt(
        DataLoadQueue.Kind kind,
        String item,
        Instant now,
        Supplier<List<DataLoadResultDTO>> load
    ) {
        Instant next = nextAttempt.get(item);
        if (next != null && next.isAfter(now)) return false;

        int count = tries.merge(item, 1, Integer::sum);
        Duration wait = RETRY.multipliedBy(1L << Math.min(count - 1, MAX_DOUBLINGS));
        nextAttempt.put(
            item,
            now.plus(wait.compareTo(MAX_WAIT) > 0 ? MAX_WAIT : wait)
        );
        if (count == ALERT_ATTEMPT) {
            log.error("Data repair ({}): still missing after {} attempts; check the data loads", item, count);
        }

        try {
            List<DataLoadResultDTO> results = load.get();
            long failures = results.stream()
                .filter(r -> r.situation() == DataLoadResultDTO.Situation.FAILED)
                .count();

            if (failures > 0) {
                metrics.repairFailed(kind);
            }

            log.warn(
                "Data repair ({}): the item was missing; {} steps, {} failures",
                item,
                results.size(),
                failures
            );
        } catch (SynchronizationService.DataLoadInProgressException e) {
            // Another data load holds the lock: the item goes back to the line for the next round.
            nextAttempt.remove(item);
            tries.merge(item, -1, Integer::sum);
            log.info("Data repair ({}) postponed: a data load is in progress", item);
        } catch (RuntimeException e) {
            metrics.repairFailed(kind);
            log.error("Data repair ({}) failed", item, e);
        }
        return true;
    }
}
