package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Password encoder of the in-memory users (/admin and /interno): SHA-256, compared in constant time.
 *
 * A slow hash (bcrypt) protects a stored hash that leaks. Here the hash lives only in memory, built at startup from
 * the same environment variable that holds the password, so a slow hash protects nothing and costs tens of
 * milliseconds of CPU on every call from the site's server (security report 20, M1). The passwords are long random
 * values (implantacao/README.md), which a fast hash does not weaken.
 */
final class Sha256PasswordEncoder implements PasswordEncoder {

    /** SHA-256 of the password, in hexadecimal. */
    @Override
    public String encode(CharSequence rawPassword) {
        return HexFormat.of().formatHex(sha256(rawPassword));
    }

    /** Compares the hashes in constant time, so the response time does not reveal the password. */
    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }

        try {
            return MessageDigest.isEqual(sha256(rawPassword), HexFormat.of().parseHex(encodedPassword));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** SHA-256 of the text in UTF-8. */
    private static byte[] sha256(CharSequence text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
