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
 * Códigos de verificação de 6 dígitos e tokens de sessão.
 *
 * O código guardado é HMAC-SHA-256(segredo, finalidade + alvo + código): sem o segredo do servidor, o banco não
 * permite testar os 1 milhão de códigos possíveis, e um código de uma finalidade ou de outro alvo (e-mail ou
 * usuário) não confere. A comparação é em tempo constante.
 */
public final class VerificationCode {

    public static final int DIGITS = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private VerificationCode() {}

    /** "000000" a "999999", uniforme. */
    public static String generate() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    public static byte[] hash(byte[] secret, VerificationPurpose purpose, String target, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal((purpose.name() + "\n" + target + "\n" + code).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA-256 indisponível", e);
        }
    }

    /** Se o código digitado confere com o hash guardado. Formato fora de 6 dígitos nunca confere. */
    public static boolean matches(byte[] stored, byte[] secret, VerificationPurpose purpose, String target, String typed) {
        if (typed == null || !typed.strip().matches("\\d{" + DIGITS + "}")) return false;
        return MessageDigest.isEqual(stored, hash(secret, purpose, target, typed.strip()));
    }

    /** Token de sessão: 32 bytes aleatórios em base64url, sem preenchimento. */
    public static String token() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static byte[] hashToken(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
