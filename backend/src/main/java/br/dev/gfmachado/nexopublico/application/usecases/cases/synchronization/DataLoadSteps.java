package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs load steps in order; on the first failure or rejection, records it and stops (later steps
 * depend on it).
 */
final class DataLoadSteps {

    private static final Logger log = LoggerFactory.getLogger(DataLoadSteps.class);

    /** Static helpers only; the class is not instantiated. */
    private DataLoadSteps() {}

    /** Runs the steps without live tracking. */
    static List<DataLoadResultDTO> execute(List<Supplier<DataLoadResultDTO>> steps) {
        return execute(steps, r -> {});
    }

    /**
     * Runs the steps in order, stopping at the first failure or rejection. A step that throws
     * becomes a FAILED result.
     *
     * @param onStepCompleted called as soon as each step ends (completed, skipped or failed), to
     *     track progress live. Runs on the data load thread; must be fast and must not throw.
     * @return the results of the steps that ran, in order
     */
    static List<DataLoadResultDTO> execute(
        List<Supplier<DataLoadResultDTO>> steps,
        Consumer<DataLoadResultDTO> onStepCompleted
    ) {
        List<DataLoadResultDTO> results = new ArrayList<>();

        for (Supplier<DataLoadResultDTO> step : steps) {
            DataLoadResultDTO r;

            try {
                r = step.get();
            } catch (RuntimeException e) {
                log.error("Data load step failed; the following ones were not executed", e);

                r = DataLoadResultDTO.failed(
                    null,
                    "etapa " + (results.size() + 1),
                    null,
                    Duration.ZERO,
                    e.toString()
                );

                results.add(r);
                onStepCompleted.accept(r);
                break;
            }

            results.add(r);
            onStepCompleted.accept(r);

            if (r.situation() == DataLoadResultDTO.Situation.REJECTED) {
                log.warn(
                    "Data load of {} ({}) rejected; the following ones were not executed: {}",
                    r.resource(),
                    r.reference(),
                    r.error()
                );
                break;
            }
        }

        return results;
    }
}
