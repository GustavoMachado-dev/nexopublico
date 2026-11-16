package br.dev.gfmachado.nexopublico.core.exception;

/** The server cannot serve the request right now (slots or queue full); retry after {@code seconds}. */
public class ServiceBusyException extends RuntimeException {

    private final int seconds;

    public ServiceBusyException() {
        this("O servidor está calculando outras análises. Tente de novo em instantes.", 5);
    }

    public ServiceBusyException(String message, int seconds) {
        super(message);
        this.seconds = seconds;
    }

    public int seconds() { return seconds; }
}
