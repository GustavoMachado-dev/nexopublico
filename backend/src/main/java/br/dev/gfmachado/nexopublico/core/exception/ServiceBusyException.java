package br.dev.gfmachado.nexopublico.core.exception;

/** O servidor não pode atender agora (vagas ou fila cheias); tente de novo depois de {@code segundos}. */
public class ServiceBusyException extends RuntimeException {

    private final int segundos;

    public ServiceBusyException() {
        this("O servidor está calculando outras análises. Tente de novo em instantes.", 5);
    }

    public ServiceBusyException(String mensagem, int segundos) {
        super(mensagem);
        this.segundos = segundos;
    }

    public int segundos() { return segundos; }
}
