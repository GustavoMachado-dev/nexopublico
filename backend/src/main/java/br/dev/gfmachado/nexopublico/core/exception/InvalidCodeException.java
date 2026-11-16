package br.dev.gfmachado.nexopublico.core.exception;

/** Verification code that is wrong, expired, already used or out of attempts; 400, always the same message. */
public class InvalidCodeException extends RuntimeException {

    public InvalidCodeException() {
        super("Código inválido ou expirado.");
    }
}
