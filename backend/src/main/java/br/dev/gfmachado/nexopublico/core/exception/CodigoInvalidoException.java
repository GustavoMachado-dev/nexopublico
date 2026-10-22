package br.dev.gfmachado.nexopublico.core.exception;

/** Código de verificação errado, expirado, já usado ou com tentativas esgotadas; 400, sempre a mesma mensagem. */
public class CodigoInvalidoException extends RuntimeException {

    public CodigoInvalidoException() {
        super("Código inválido ou expirado. Peça um código novo se for preciso.");
    }
}
