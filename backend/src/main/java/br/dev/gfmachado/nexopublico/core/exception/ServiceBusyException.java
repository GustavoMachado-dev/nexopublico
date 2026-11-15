package br.dev.gfmachado.nexopublico.core.exception;

/** O servidor não pode atender agora (vagas ou fila cheias); tente de novo depois de {@code seconds}. */
public class ServiceBusyException extends RuntimeException {

    private final int seconds;

    public ServiceBusyException() {
        this("O servidor está calculando outras análises. Tente de novo em instantes.", 5);
    }

    public ServiceBusyException(String mensagem, int seconds) {
        super(mensagem);
        this.seconds = seconds;
    }

    public int seconds() { return seconds; }
}
