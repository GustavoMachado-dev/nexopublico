package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Formato das chaves de API pessoais: "nx_" + 32 bytes aleatórios em base64url. Guarda-se o SHA-256 da chave
 * inteira e os 11 primeiros caracteres como prefixo de identificação.
 */
public final class GeneratedApiKey {

    public static final String START = "nx_";
    private static final int PREFIX_LENGTH = 11;

    private GeneratedApiKey() {}

    public record NewEntry(String chave, String prefixo, byte[] hash) {}

    public static NewEntry generate() {
        String chave = START + VerificationCode.token();
        return new NewEntry(chave, chave.substring(0, PREFIX_LENGTH), VerificationCode.hashToken(chave));
    }

    /** Se o texto tem o formato de uma chave (antes de consultar o banco). */
    public static boolean validFormat(String chave) {
        return chave != null && chave.matches("nx_[A-Za-z0-9_-]{43}");
    }
}
