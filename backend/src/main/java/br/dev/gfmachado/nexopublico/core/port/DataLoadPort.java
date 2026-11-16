package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;

import java.util.List;
import java.util.Optional;

/**
 * Record of data loads ({@code controle.carga}). Each operation is persisted in its own transaction, so that
 * a failure during the load still leaves a record that it failed.
 */
public interface DataLoadPort {

    int start(NewDataLoad load);

    void complete(int loadId, int rowsRead, int rowsWritten);

    /** @param columns Header received; @param warning difference that did not block the load, or null. */
    void complete(int loadId, int rowsRead, int rowsWritten, List<String> columns, String warning);

    void markFailed(int loadId, String error);

    /** Validation rejected the file; nothing from it was persisted. */
    void reject(int loadId, DataLoadRejectedException.Reason reason, String message);

    /** Last completed data load of the resource from the same origin (URL), if any. */
    Optional<LatestDataLoad> lastCompleted(String resource, String origin);

    /**
     * @param mappingVersion Version of the scripts or converter used in that load.
     * @param columns          Header received (null in loads that predate validation).
     */
    record LatestDataLoad(byte[] hash, int mappingVersion, Integer rowsRead, Integer rowsWritten,
                       List<String> columns) {

        /** Baseline for validating the next load, if this one has the required counts. */
        public Optional<DataLoadValidation.Previous> forValidation(int currentVersion) {
            if (rowsRead == null || rowsWritten == null) return Optional.empty();
            return Optional.of(new DataLoadValidation.Previous(rowsRead, rowsWritten, mappingVersion == currentVersion,
                    columns));
        }
    }
}
