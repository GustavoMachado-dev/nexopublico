package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.port.DataLoadMetricsPort;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.rule.DataCoverage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Automatic data repair, one round per call of repair(), with a clock the test moves and a fake synchronization
 * service in place of the data loads.
 */
class DataRepairTest {

    private static final Duration SECOND = Duration.ofSeconds(1);

    private final MovableClock clock = new MovableClock(Instant.parse("2026-12-17T12:00:00Z"));
    private final List<String> loads = new ArrayList<>();
    private final List<LocalDate> askedDays = new ArrayList<>();
    private DataCoverage.Gap gap = new DataCoverage.Gap(List.of(), List.of());
    private Supplier<List<DataLoadResultDTO>> outcome = List::of;
    private final List<DataLoadQueue.Kind> repairFailures = new ArrayList<>();
    private DataRepair repair;

    @BeforeEach
    void setUp() {
        SynchronizationService synchronization = new SynchronizationService(
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null
        ) {
            @Override
            public DataCoverage.Gap missingData(LocalDate today) {
                askedDays.add(today);
                return gap;
            }

            @Override
            public List<DataLoadResultDTO> loadRegistries(int term, boolean force) {
                loads.add("legislatura " + term);
                return outcome.get();
            }

            @Override
            public List<DataLoadResultDTO> loadYear(int year, boolean force) {
                loads.add("ano " + year);
                return outcome.get();
            }
        };

        DataLoadMetricsPort metrics = new DataLoadMetricsPort() {
            @Override
            public void loadFinished(DataLoadQueue.Kind kind, List<DataLoadResultDTO> steps, Duration duration) {
            }

            @Override
            public void loadFailed(DataLoadQueue.Kind kind, Duration duration) {
            }

            @Override
            public void repairFailed(DataLoadQueue.Kind kind) {
                repairFailures.add(kind);
            }
        };

        repair = new DataRepair(synchronization, metrics, clock);
    }

    @Test
    void emptyGapLoadsNothing() {
        clock.set(Instant.parse("2027-01-01T02:00:00Z"));

        repair.repair();

        assertThat(askedDays).containsExactly(LocalDate.of(2026, 12, 31));
        assertThat(loads).isEmpty();
    }

    @Test
    void termsComeBeforeYearsOneItemPerRound() {
        gap = new DataCoverage.Gap(List.of(57), List.of(2026, 2025));

        repair.repair();
        repair.repair();
        repair.repair();
        repair.repair();

        assertThat(loads).containsExactly(
            "legislatura 57",
            "ano 2026",
            "ano 2025"
        );
    }

    @Test
    void itemStillMissingWaitsDoublingUpToTheCap() {
        gap = new DataCoverage.Gap(List.of(), List.of(2026));
        List<Duration> expected = List.of(
            Duration.ofHours(1),
            Duration.ofHours(2),
            Duration.ofHours(4),
            Duration.ofHours(8),
            Duration.ofHours(16),
            DataRepair.MAX_WAIT,
            DataRepair.MAX_WAIT
        );

        repair.repair();

        for (Duration wait : expected) {
            int before = loads.size();

            clock.advance(wait.minus(SECOND));
            repair.repair();
            assertThat(loads).as("no attempt before %s", wait).hasSize(before);

            clock.advance(SECOND);
            repair.repair();
            assertThat(loads).as("attempt after %s", wait).hasSize(before + 1);
        }
    }

    @Test
    void loadInProgressGivesTheAttemptBack() {
        gap = new DataCoverage.Gap(List.of(), List.of(2026));
        outcome = () -> {
            throw new SynchronizationService.DataLoadInProgressException();
        };

        repair.repair();

        outcome = List::of;
        repair.repair();

        assertThat(loads).hasSize(2);

        clock.advance(DataRepair.RETRY.minus(SECOND));
        repair.repair();
        assertThat(loads).hasSize(2);

        clock.advance(SECOND);
        repair.repair();
        assertThat(loads).hasSize(3);
        assertThat(repairFailures).isEmpty();
    }

    @Test
    void failedLoadDoesNotPropagateAndWaits() {
        gap = new DataCoverage.Gap(List.of(), List.of(2026));
        outcome = () -> {
            throw new IllegalStateException("Câmara fora do ar");
        };

        assertThatNoException().isThrownBy(repair::repair);
        assertThatNoException().isThrownBy(repair::repair);

        assertThat(loads).containsExactly("ano 2026");
        assertThat(repairFailures).containsExactly(DataLoadQueue.Kind.YEAR);
    }

    @Test
    void failedStepCountsAsARepairFailure() {
        gap = new DataCoverage.Gap(List.of(57), List.of());
        outcome = () -> List.of(
            DataLoadResultDTO.failed(
                null,
                "deputados",
                57,
                Duration.ZERO,
                "HTTP 503"
            )
        );

        repair.repair();

        assertThat(repairFailures).containsExactly(DataLoadQueue.Kind.REFERENCE_DATA);
    }

    /** Clock fixed at an instant the test moves forward. */
    private static final class MovableClock extends Clock {

        private Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void set(Instant instant) {
            now = instant;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
