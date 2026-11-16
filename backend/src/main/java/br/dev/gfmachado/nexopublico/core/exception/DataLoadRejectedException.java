package br.dev.gfmachado.nexopublico.core.exception;

/**
 * The Chamber file failed validation and the data load was undone: the database keeps the last good load.
 * Thrown inside the data load transaction, so the rollback happens before any write takes effect.
 */
public class DataLoadRejectedException extends RuntimeException {

    public enum Reason {
        /** Columns used by the load scripts are missing: the Chamber changed the file format. */
        FORMATO,
        /** The file came empty, shrank too much or had too many rows discarded during conversion. */
        SANIDADE
    }

    private final Reason reason;

    public DataLoadRejectedException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() { return reason; }
}
