package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Runs load steps in order; on the first failure or rejection, records it and stops (later steps depend on it). */
final class DataLoadSteps {

    private static final Logger log = LoggerFactory.getLogger(DataLoadSteps.class);

    private DataLoadSteps() {}

    static List<DataLoadResultDTO> execute(List<Supplier<DataLoadResultDTO>> steps) {
        return execute(steps, r -> {});
    }

    /**
     * @param onStepCompleted called as soon as each step ends (completed, skipped or failed), to track
     *                        progress live. Runs on the data load thread; must be fast and must not throw.
     */
    static List<DataLoadResultDTO> execute(List<Supplier<DataLoadResultDTO>> steps,
                                            Consumer<DataLoadResultDTO> onStepCompleted) {
        List<DataLoadResultDTO> results = new ArrayList<>();
        for (Supplier<DataLoadResultDTO> etapa : steps) {
            DataLoadResultDTO r;
            try {
                r = etapa.get();
            } catch (RuntimeException e) {
                log.error("Data load step failed; the following ones were not executed", e);
                r = DataLoadResultDTO.failed(null, "etapa " + (results.size() + 1), null, Duration.ZERO, e.toString());
                results.add(r);
                onStepCompleted.accept(r);
                break;
            }
            results.add(r);
            onStepCompleted.accept(r);
            if (r.situation() == DataLoadResultDTO.Situation.RECUSADA) {
                log.warn("Data load of {} ({}) rejected; the following ones were not executed: {}", r.resource(),
                        r.reference(), r.error());
                break;
            }
        }
        return results;
    }
}
