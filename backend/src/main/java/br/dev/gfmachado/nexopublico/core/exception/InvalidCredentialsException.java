package br.dev.gfmachado.nexopublico.core.exception;

/**
 * Wrong e-mail or password, or invalid session; 401. The message is the same for a nonexistent account and a
 * wrong password, so as not to reveal who has an account.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("E-mail ou senha incorretos.");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
