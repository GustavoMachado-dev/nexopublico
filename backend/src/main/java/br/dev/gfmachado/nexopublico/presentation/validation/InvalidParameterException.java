package br.dev.gfmachado.nexopublico.presentation.validation;

/** Combinação inválida de parâmetros que a validação declarativa não cobre (ex.: intervalo de datas). */
public class InvalidParameterException extends RuntimeException {

    private final String field;

    public InvalidParameterException(String field, String mensagem) {
        super(mensagem);
        this.field = field;
    }

    public String field() { return field; }
}
