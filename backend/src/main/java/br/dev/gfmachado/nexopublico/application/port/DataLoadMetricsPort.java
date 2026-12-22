package br.dev.gfmachado.nexopublico.application.port;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;

import java.time.Duration;
import java.util.List;

/**
 * Operational metrics of the data loads: how long each one took, what it read and wrote, and how it ended. An
 * application port and not a core one: the measurements describe how the service runs, not a rule of the domain.
 * Implemented in infrastructure/observability with Micrometer, exported over OTLP.
 */
public interface DataLoadMetricsPort {

    /**
     * A data load returned its steps (one per Chamber file or resource), whatever their situation.
     *
     * @param duration time inside the load lock, without the export files and the cache invalidation that follow
     */
    void loadFinished(DataLoadQueue.Kind kind, List<DataLoadResultDTO> steps, Duration duration);

    /** A data load threw instead of returning its steps. */
    void loadFailed(DataLoadQueue.Kind kind, Duration duration);

    /** An attempt of the automatic data repair to load a missing item (reference data or a year) failed. */
    void repairFailed(DataLoadQueue.Kind kind);
}
