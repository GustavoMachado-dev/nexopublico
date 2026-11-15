package br.dev.gfmachado.nexopublico.core.exception;

/** Código de verificação errado, expirado, já usado ou com tentativas esgotadas; 400, sempre a mesma mensagem. */
public class InvalidCodeException extends RuntimeException {

    public InvalidCodeException() {
        super("Código inválido ou expirado.");
    }
}
