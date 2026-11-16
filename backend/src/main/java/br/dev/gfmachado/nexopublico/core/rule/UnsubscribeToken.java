package br.dev.gfmachado.nexopublico.core.rule;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/**
 * Token for the alert unsubscribe link: HMAC-SHA-256(secret, "DESCADASTRO" + account id), 16 bytes in
 * base64url. It is not stored: the server recomputes it. It only allows turning off that account's alerts.
 */
public final class UnsubscribeToken {

    private UnsubscribeToken() {}

    public static String generate(byte[] secret, long userId) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(secret, userId));
    }

    public static boolean matches(byte[] secret, long userId, String token) {
        if (token == null || token.length() > 64) return false;
        byte[] receivedValue;
        try {
            receivedValue = Base64.getUrlDecoder().decode(token.strip());
        } catch (IllegalArgumentException e) {
            return false;
        }
        return MessageDigest.isEqual(receivedValue, hmac(secret, userId));
    }

    private static byte[] hmac(byte[] secret, long userId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Arrays.copyOf(mac.doFinal(("DESCADASTRO\n" + userId).getBytes(StandardCharsets.UTF_8)), 16);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA-256 indisponível", e);
        }
    }
}
