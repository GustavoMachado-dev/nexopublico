package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Format of personal API keys: "nx_" + 32 random bytes in base64url. The SHA-256 of the whole key is stored,
 * along with the first 11 characters as an identifying prefix.
 */
public final class GeneratedApiKey {

    public static final String START = "nx_";
    private static final int PREFIX_LENGTH = 11;

    private GeneratedApiKey() {}

    public record NewEntry(String key, String prefix, byte[] hash) {}

    /** New key, with its identifying prefix and the SHA-256 to store. */
    public static NewEntry generate() {
        String key = START + VerificationCode.token();
        return new NewEntry(key, key.substring(0, PREFIX_LENGTH), VerificationCode.hashToken(key));
    }

    /** Whether the text has the format of a key (before querying the database). */
    public static boolean validFormat(String key) {
        return key != null && key.matches("nx_[A-Za-z0-9_-]{43}");
    }
}
