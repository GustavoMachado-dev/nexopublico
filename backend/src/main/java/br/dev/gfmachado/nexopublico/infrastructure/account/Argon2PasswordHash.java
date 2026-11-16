package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Argon2id with the parameters recommended by Spring Security 5.8+ (16-byte salt, 32-byte hash, 1 thread,
 * 19 MiB, 2 iterations: OWASP's minimum recommendations). The hash carries the parameters, so changing them later
 * does not invalidate passwords already stored.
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
