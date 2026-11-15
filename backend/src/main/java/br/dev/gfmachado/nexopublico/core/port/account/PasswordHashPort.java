package br.dev.gfmachado.nexopublico.core.port.account;

/** Hash de senha (Argon2id na implementação). Lento de propósito: cerca de 100 ms por operação. */
public interface PasswordHashPort {

    String generate(String password);

    boolean matches(String password, String hash);
}
