package br.dev.gfmachado.nexopublico.core.exception;

/** O cliente passou de um limite próprio (ex.: pedidos à Câmara por hora); tente de novo depois de {@code seconds}. */
public class LimitExceededException extends RuntimeException {

    private final int seconds;

    public LimitExceededException(String message, int seconds) {
        super(message);
        this.seconds = seconds;
    }

    public int seconds() { return seconds; }
}
