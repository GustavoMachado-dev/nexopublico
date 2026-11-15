package br.dev.gfmachado.nexopublico.presentation.validation;

/** Combinação inválida de parâmetros que a validação declarativa não cobre (ex.: intervalo de datas). */
public class InvalidParameterException extends RuntimeException {

    private final String campo;

    public InvalidParameterException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String campo() { return campo; }
}
