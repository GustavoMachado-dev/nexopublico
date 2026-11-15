package br.dev.gfmachado.nexopublico.core.exception;

/**
 * E-mail ou senha incorretos, ou sessão inválida; 401. A mensagem é a mesma para conta inexistente e senha
 * errada, para não revelar quem tem conta.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("E-mail ou senha incorretos.");
    }

    public InvalidCredentialsException(String mensagem) {
        super(mensagem);
    }
}
