package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Optional;

/**
 * Password policy (NIST SP 800-63B): from {@value #MIN} to {@value #MAX} characters, with no composition
 * rules. Passwords that appear in known breaches are rejected separately (LeakedPasswordPort).
 */
public final class PasswordPolicy {

    public static final int MIN = 10;
    public static final int MAX = 128;

    private PasswordPolicy() {}

    /** Message describing the problem, or empty if the password meets the policy. Counts characters, not bytes. */
    public static Optional<String> problem(String password) {
        if (password == null) return Optional.of("Informe uma senha.");
        int size = password.codePointCount(0, password.length());
        if (size < MIN) return Optional.of("A senha precisa ter pelo menos " + MIN + " caracteres.");
        if (size > MAX) return Optional.of("A senha pode ter no máximo " + MAX + " caracteres.");
        if (password.isBlank()) return Optional.of("Senha inválida.");
        return Optional.empty();
    }
}
