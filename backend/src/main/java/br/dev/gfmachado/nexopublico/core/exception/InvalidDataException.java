package br.dev.gfmachado.nexopublico.core.exception;

/** Um dado enviado não atende a uma regra do domínio (ex.: senha curta demais); 400, com o campo. */
public class InvalidDataException extends RuntimeException {

    private final String field;

    public InvalidDataException(String field, String mensagem) {
        super(mensagem);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
