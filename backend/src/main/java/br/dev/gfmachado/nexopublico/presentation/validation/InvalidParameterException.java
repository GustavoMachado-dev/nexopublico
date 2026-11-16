package br.dev.gfmachado.nexopublico.presentation.validation;

/** Invalid combination of parameters that declarative validation does not cover (e.g. a date range). */
public class InvalidParameterException extends RuntimeException {

    private final String field;

    public InvalidParameterException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() { return field; }
}
