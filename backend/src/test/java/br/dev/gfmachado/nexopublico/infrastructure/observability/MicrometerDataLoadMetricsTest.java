package br.dev.gfmachado.nexopublico.infrastructure.observability;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Data load metrics: one timer per load, one per step, rows per resource, with closed tag values. */
class MicrometerDataLoadMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerDataLoadMetrics metrics = new MicrometerDataLoadMetrics(registry);

    @Test
    void finishedLoadRecordsItsOutcomeStepsAndRows() {
        metrics.loadFinished(
            DataLoadQueue.Kind.YEAR,
            List.of(
                DataLoadResultDTO.completed(1, "votacoes", 2026, 120, 100, 20, Duration.ofSeconds(3)),
                DataLoadResultDTO.unchanged("eventos", 2026, Duration.ofSeconds(1))
            ),
            Duration.ofSeconds(5)
        );

        assertThat(registry.get(MicrometerDataLoadMetrics.LOAD)
                .tag("kind", "year")
                .tag("outcome", "completed")
                .timer()
                .count())
            .isEqualTo(1);
        assertThat(registry.get(MicrometerDataLoadMetrics.STEP)
                .tag("resource", "eventos")
                .tag("situation", "no_changes")
                .timer()
                .count())
            .isEqualTo(1);
        assertThat(registry.get(MicrometerDataLoadMetrics.ROWS)
                .tag("resource", "votacoes")
                .tag("operation", "written")
                .counter()
                .count())
            .isEqualTo(100);
    }

    @Test
    void outcomeFollowsTheWorstStep() {
        DataLoadResultDTO completed = DataLoadResultDTO.completed(1, "deputados", 57, 1, 1, 0, Duration.ZERO);
        DataLoadResultDTO unchanged = DataLoadResultDTO.unchanged("orgaos", 57, Duration.ZERO);
        DataLoadResultDTO failed = DataLoadResultDTO.failed(null, "frentes", 57, Duration.ZERO, "HTTP 503");

        assertThat(MicrometerDataLoadMetrics.outcome(List.of(completed, failed))).isEqualTo("failed");
        assertThat(MicrometerDataLoadMetrics.outcome(List.of(unchanged, completed))).isEqualTo("completed");
        assertThat(MicrometerDataLoadMetrics.outcome(List.of(unchanged))).isEqualTo("unchanged");
    }

    @Test
    void thrownLoadAndRepairFailuresAreCounted() {
        metrics.loadFailed(DataLoadQueue.Kind.EXPENSES, Duration.ofSeconds(2));
        metrics.repairFailed(DataLoadQueue.Kind.REFERENCE_DATA);

        assertThat(registry.get(MicrometerDataLoadMetrics.LOAD)
                .tag("kind", "expenses")
                .tag("outcome", "error")
                .timer()
                .count())
            .isEqualTo(1);
        assertThat(registry.get(MicrometerDataLoadMetrics.REPAIR_FAILURES)
                .tag("kind", "reference_data")
                .counter()
                .count())
            .isEqualTo(1);
    }
}
