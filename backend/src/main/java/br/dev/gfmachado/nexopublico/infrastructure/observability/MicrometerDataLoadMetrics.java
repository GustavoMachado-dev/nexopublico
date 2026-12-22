package br.dev.gfmachado.nexopublico.infrastructure.observability;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.port.DataLoadMetricsPort;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Data load metrics in Micrometer, pushed over OTLP with the others (application.properties, "Observability").
 *
 *   nexopublico.data.load          timer per load: kind, outcome (completed, unchanged, failed, error)
 *   nexopublico.data.load.step     timer per Chamber file or resource: kind, resource, situation
 *   nexopublico.data.load.rows     counter of rows: kind, resource, operation (read, written, ignored)
 *   nexopublico.data.repair.failures  counter of failed repair attempts: kind
 *
 * Every tag has a closed set of values (the load kinds, the Chamber resources, the situations): no year, term or
 * error message, which would create a series per value.
 */
@Component
public class MicrometerDataLoadMetrics implements DataLoadMetricsPort {

    /** Timer of each whole data load. */
    static final String LOAD = "nexopublico.data.load";

    /** Timer of each step of a data load. */
    static final String STEP = "nexopublico.data.load.step";

    /** Counter of the rows read, written and ignored by the steps. */
    static final String ROWS = "nexopublico.data.load.rows";

    /** Counter of the failed attempts of the data repair. */
    static final String REPAIR_FAILURES = "nexopublico.data.repair.failures";

    private final MeterRegistry registry;

    /** Registers the meters in the application's registry. */
    public MicrometerDataLoadMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    /** Records the load's duration and outcome, then each step's duration and rows. */
    @Override
    public void loadFinished(DataLoadQueue.Kind kind, List<DataLoadResultDTO> steps, Duration duration) {
        String kindTag = tag(kind);
        load(kindTag, outcome(steps)).record(duration);
        steps.forEach(step -> step(kindTag, step));
    }

    /** Records the load's duration with the outcome "error". */
    @Override
    public void loadFailed(DataLoadQueue.Kind kind, Duration duration) {
        load(tag(kind), "error").record(duration);
    }

    /** Counts one failed attempt for the kind of item. */
    @Override
    public void repairFailed(DataLoadQueue.Kind kind) {
        Counter.builder(REPAIR_FAILURES)
            .description("Failed attempts of the automatic data repair")
            .tag("kind", tag(kind))
            .register(registry)
        .increment();
    }

    /** Timer of the whole load, per kind and outcome. */
    private Timer load(String kind, String outcome) {
        return Timer.builder(LOAD)
            .description("Data loads from the Chamber's files and API")
            .tag("kind", kind)
            .tag("outcome", outcome)
        .register(registry);
    }

    /** Records the step's duration and its rows read, written and ignored. */
    private void step(String kind, DataLoadResultDTO step) {
        String resource = Objects.requireNonNullElse(step.resource(), "unknown");

        if (step.duration() != null) {
            Timer.builder(STEP)
                .description("Steps of the data loads, one per Chamber file or resource")
                .tag("kind", kind)
                .tag("resource", resource)
                .tag("situation", tag(step.situation()))
                .register(registry)
            .record(step.duration());
        }

        rows(kind, resource, "read").increment(step.rowsRead());
        rows(kind, resource, "written").increment(step.rowsWritten());
        rows(kind, resource, "ignored").increment(step.rowsIgnored());
    }

    /** Counter of the rows of a resource for one operation. */
    private Counter rows(String kind, String resource, String operation) {
        return Counter.builder(ROWS)
            .description("Rows of the data loads")
            .tag("kind", kind)
            .tag("resource", resource)
            .tag("operation", operation)
        .register(registry);
    }

    /**
     * How the load ended: failed when a step failed or was rejected, completed when a step wrote new data, unchanged
     * otherwise (files identical to the last load, or not published yet).
     */
    static String outcome(List<DataLoadResultDTO> steps) {
        boolean failed = (steps.stream()
            .map(DataLoadResultDTO::situation)
            .anyMatch(s -> s == DataLoadResultDTO.Situation.FAILED || s == DataLoadResultDTO.Situation.REJECTED)
        );

        if (failed) {
            return "failed";
        }

        boolean completed = steps.stream().anyMatch(s -> s.situation() == DataLoadResultDTO.Situation.COMPLETED);
        return completed ? "completed" : "unchanged";
    }

    /** Tag value of an enum constant: its name in lower case (REFERENCE_DATA becomes reference_data). */
    private static String tag(Enum<?> constant) {
        return constant.name().toLowerCase(Locale.ROOT);
    }
}
