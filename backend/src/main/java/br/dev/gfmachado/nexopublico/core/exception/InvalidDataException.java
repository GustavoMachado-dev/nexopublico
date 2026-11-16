package br.dev.gfmachado.nexopublico.core.exception;

/** A submitted value breaks a domain rule (e.g. a password that is too short); 400, with the field. */
public class InvalidDataException extends RuntimeException {

    private final String field;

    public InvalidDataException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
