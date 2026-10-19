package br.dev.gfmachado.nexopublico.core.exception;

/** O cliente passou de um limite próprio (ex.: pedidos à Câmara por hora); tente de novo depois de {@code segundos}. */
public class LimiteExcedidoException extends RuntimeException {

    private final int segundos;

    public LimiteExcedidoException(String mensagem, int segundos) {
        super(mensagem);
        this.segundos = segundos;
    }

    public int segundos() { return segundos; }
}
