package br.dev.gfmachado.nexopublico.presentation.validation;

/** Combinação inválida de parâmetros que a validação declarativa não cobre (ex.: intervalo de datas). */
public class ParametroInvalidoException extends RuntimeException {

    private final String campo;

    public ParametroInvalidoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String campo() { return campo; }
}
