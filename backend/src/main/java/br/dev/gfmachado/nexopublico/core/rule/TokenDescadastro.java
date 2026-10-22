package br.dev.gfmachado.nexopublico.core.rule;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/**
 * Token do link de descadastro dos alertas: HMAC-SHA-256(segredo, "DESCADASTRO" + id da conta), 16 bytes em
 * base64url. Não é guardado: o servidor o recalcula. Só permite desligar os alertas daquela conta.
 */
public final class TokenDescadastro {

    private TokenDescadastro() {}

    public static String gerar(byte[] segredo, long usuarioId) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(segredo, usuarioId));
    }

    public static boolean confere(byte[] segredo, long usuarioId, String token) {
        if (token == null || token.length() > 64) return false;
        byte[] recebido;
        try {
            recebido = Base64.getUrlDecoder().decode(token.strip());
        } catch (IllegalArgumentException e) {
            return false;
        }
        return MessageDigest.isEqual(recebido, hmac(segredo, usuarioId));
    }

    private static byte[] hmac(byte[] segredo, long usuarioId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo, "HmacSHA256"));
            return Arrays.copyOf(mac.doFinal(("DESCADASTRO\n" + usuarioId).getBytes(StandardCharsets.UTF_8)), 16);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA-256 indisponível", e);
        }
    }
}
