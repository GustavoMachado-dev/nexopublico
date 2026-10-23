package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Formato das chaves de API pessoais: "nx_" + 32 bytes aleatórios em base64url. Guarda-se o SHA-256 da chave
 * inteira e os 11 primeiros caracteres como prefixo de identificação.
 */
public final class ChaveApiGerada {

    public static final String INICIO = "nx_";
    private static final int TAMANHO_PREFIXO = 11;

    private ChaveApiGerada() {}

    public record Nova(String chave, String prefixo, byte[] hash) {}

    public static Nova gerar() {
        String chave = INICIO + CodigoVerificacao.token();
        return new Nova(chave, chave.substring(0, TAMANHO_PREFIXO), CodigoVerificacao.hashToken(chave));
    }

    /** Se o texto tem o formato de uma chave (antes de consultar o banco). */
    public static boolean formatoValido(String chave) {
        return chave != null && chave.matches("nx_[A-Za-z0-9_-]{43}");
    }
}
