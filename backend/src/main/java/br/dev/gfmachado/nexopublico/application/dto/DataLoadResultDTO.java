package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;

import java.time.Duration;

/**
 * Result of a data load.
 *
 * @param loadId      Row of {@code controle.carga}; null when nothing was written (unchanged, unavailable).
 * @param reference   Year or legislative term of the load; null for single files.
 * @param rowsIgnored Read but not written (e.g. leadership entries, with no deputy).
 * @param error       Message when the situation is {@code FALHOU} or {@code RECUSADA} (with the reason).
 */
public record DataLoadResultDTO(
        Integer  loadId,
        String   resource,
        Integer  reference,
        Situation situation,
        int      rowsRead,
        int      rowsWritten,
        int      rowsIgnored,
        Duration duration,
        String   error
) {

    public enum Situation {
        CONCLUIDA,
        /** The file is identical to the one of the last completed load; nothing was rewritten. */
        SEM_MUDANCAS,
        /** The file does not exist yet (e.g. a year with no data). */
        INDISPONIVEL,
        FALHOU,
        /** The file failed validation (format or sanity); the load was rolled back and the database is unchanged. */
        RECUSADA
    }

    public static DataLoadResultDTO completed(int loadId, String resource, Integer reference, int readRows, int writtenRows,
                                              int ignoredItems, Duration duration) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.CONCLUIDA, readRows, writtenRows, ignoredItems,
                duration, null);
    }

    public static DataLoadResultDTO unchanged(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.SEM_MUDANCAS, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO unavailable(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.INDISPONIVEL, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO rejected(int loadId, String resource, Integer reference, Duration duration,
                                             DataLoadRejectedException e) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.RECUSADA, 0, 0, 0, duration,
                e.reason() + ": " + e.getMessage());
    }

    public static DataLoadResultDTO failed(Integer loadId, String resource, Integer reference, Duration duration,
                                           String error) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.FALHOU, 0, 0, 0, duration, error);
    }
}
