package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Argon2id com os parâmetros recomendados pelo Spring Security 5.8+ (16 bytes de sal, 32 de hash, 1 thread,
 * 19 MiB, 2 iterações: as recomendações mínimas do OWASP). O hash carrega os parâmetros, então mudá-los depois
 * não invalida as senhas já gravadas.
 */
@Component
public class Argon2PasswordHash implements PasswordHashPort {

    private final Argon2PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    @Override
    public String generate(String password) {
        return encoder.encode(password);
    }

    @Override
    public boolean matches(String password, String hash) {
        return encoder.matches(password, hash);
    }
}
