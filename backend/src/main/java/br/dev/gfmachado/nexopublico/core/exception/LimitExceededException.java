package br.dev.gfmachado.nexopublico.core.exception;

/** The client exceeded one of its own limits (e.g. requests to the Chamber per hour); retry after {@code seconds}. */
public class LimitExceededException extends RuntimeException {

    private final int seconds;

    public LimitExceededException(String message, int seconds) {
        super(message);
        this.seconds = seconds;
    }

    public int seconds() { return seconds; }
}
