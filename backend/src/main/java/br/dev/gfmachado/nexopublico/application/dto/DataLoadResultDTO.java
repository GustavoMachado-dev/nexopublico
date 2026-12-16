package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;

import java.time.Duration;

/**
 * Result of a data load.
 *
 * loadId identifies a row of controle.carga; it is null when nothing was written
 * (unchanged or unavailable). reference is the year or legislative term of the
 * load, or null for single files. rowsIgnored counts rows read but not written
 * (e.g. leadership entries with no deputy). error holds the message for FAILED
 * or REJECTED (including the reason), and is null for the other situations.
 */
public record DataLoadResultDTO(
    Integer loadId,
    String resource,
    Integer reference,
    Situation situation,
    int rowsRead,
    int rowsWritten,
    int rowsIgnored,
    Duration duration,
    String error
) {

    public enum Situation implements CodedEnum {
        COMPLETED("CONCLUIDA"),

        /** The file is identical to the one of the last completed load; nothing was rewritten. */
        NO_CHANGES("SEM_MUDANCAS"),

        /** The file does not exist yet (e.g. a year with no data). */
        UNAVAILABLE("INDISPONIVEL"),

        FAILED("FALHOU"),

        /** The file failed validation (format or sanity); the load was rolled back and the database is unchanged. */
        REJECTED("RECUSADA");

        private final String code;

        Situation(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Situation fromCode(String code) { return CodedEnum.fromCode(Situation.class, code); }
    }

    public static DataLoadResultDTO completed(
        int loadId,
        String resource,
        Integer reference,
        int readRows,
        int writtenRows,
        int ignoredItems,
        Duration duration
    ) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.COMPLETED, readRows, writtenRows, ignoredItems, duration, null);
    }

    public static DataLoadResultDTO unchanged(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.NO_CHANGES, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO unavailable(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.UNAVAILABLE, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO rejected(
        int loadId,
        String resource,
        Integer reference,
        Duration duration,
        DataLoadRejectedException e
    ) {
        return new DataLoadResultDTO(
            loadId,
            resource,
            reference,
            Situation.REJECTED,
            0,
            0,
            0,
            duration,
            e.reason() + ": " + e.getMessage()
        );
    }

    public static DataLoadResultDTO failed(
        Integer loadId,
        String resource,
        Integer reference,
        Duration duration,
        String error
    ) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.FAILED, 0, 0, 0, duration, error);
    }
}
