package br.dev.gfmachado.nexopublico.core.exception;

/**
 * E-mail ou senha incorretos, ou sessão inválida; 401. A mensagem é a mesma para conta inexistente e senha
 * errada, para não revelar quem tem conta.
 */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha incorretos.");
    }

    public CredenciaisInvalidasException(String mensagem) {
        super(mensagem);
    }
}
