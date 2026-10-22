package br.dev.gfmachado.nexopublico.core.exception;

/** Um dado enviado não atende a uma regra do domínio (ex.: senha curta demais); 400, com o campo. */
public class DadoInvalidoException extends RuntimeException {

    private final String campo;

    public DadoInvalidoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String campo() {
        return campo;
    }
}
