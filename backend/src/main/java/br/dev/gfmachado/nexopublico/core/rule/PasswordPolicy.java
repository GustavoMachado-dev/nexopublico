package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Optional;

/**
 * Política de senha (NIST SP 800-63B): de {@value #MINIMO} a {@value #MAXIMO} caracteres, sem regras de
 * composição. Senhas que aparecem em vazamentos conhecidos são recusadas à parte (LeakedPasswordPort).
 */
public final class PasswordPolicy {

    public static final int MIN = 10;
    public static final int MAX = 128;

    private PasswordPolicy() {}

    /** Message do problema, ou vazio se a senha atende à política. Conta caracteres, não bytes. */
    public static Optional<String> problem(String password) {
        if (password == null) return Optional.of("Informe uma senha.");
        int size = password.codePointCount(0, password.length());
        if (size < MIN) return Optional.of("A senha precisa ter pelo menos " + MIN + " caracteres.");
        if (size > MAX) return Optional.of("A senha pode ter no máximo " + MAX + " caracteres.");
        if (password.isBlank()) return Optional.of("Senha inválida.");
        return Optional.empty();
    }
}
