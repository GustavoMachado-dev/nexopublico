package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 6-digit verification codes and session tokens.
 *
 * The stored code is HMAC-SHA-256(secret, purpose + target + code): without the server's secret, the database does
 * not allow testing the 1 million possible codes, and a code for another purpose or another target (email or
 * user) does not match. The comparison is constant-time.
 */
public final class VerificationCode {

    public static final int DIGITS = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private VerificationCode() {}

    /** "000000" to "999999", uniformly distributed. */
    public static String generate() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /** HMAC-SHA-256(secret, purpose + target + code): the value stored for a code. */
    public static byte[] hash(byte[] secret, VerificationPurpose purpose, String target, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal((purpose.name() + "\n" + target + "\n" + code).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA-256 indisponível", e);
        }
    }

    /** Whether the typed code matches the stored hash. Anything other than 6 digits never matches. */
    public static boolean matches(byte[] stored, byte[] secret, VerificationPurpose purpose, String target, String typed) {
        if (typed == null || !typed.strip().matches("\\d{" + DIGITS + "}")) return false;
        return MessageDigest.isEqual(stored, hash(secret, purpose, target, typed.strip()));
    }

    /** Session token: 32 random bytes in base64url, without padding. */
    public static String token() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** SHA-256 of a token: the value stored for it. */
    public static byte[] hashToken(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
