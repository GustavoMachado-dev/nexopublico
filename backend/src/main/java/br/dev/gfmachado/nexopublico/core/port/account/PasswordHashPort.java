package br.dev.gfmachado.nexopublico.core.port.account;

/** Password hashing (Argon2id in the implementation). Slow on purpose: about 100 ms per operation. */
public interface PasswordHashPort {

    String generate(String password);

    boolean matches(String password, String hash);
}
