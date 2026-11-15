package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Normalização de e-mail para o cadastro: sem espaços nas pontas e com o domínio em minúsculas. A parte local é
 * mantida como digitada (alguns provedores diferenciam maiúsculas); a unicidade compara {@link #chave} (tudo em
 * minúsculas), igual ao índice único de conta.usuario.
 *
 * A validação é de formato, não de existência: só o código enviado prova que o endereço é de quem o digitou.
 */
public final class NormalizedEmail {

    private static final int MAX_SIZE = 254;
    private static final Pattern LOCAL = Pattern.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}");
    private static final Pattern DOMAIN = Pattern.compile(
            "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");

    private NormalizedEmail() {}

    public static Optional<String> from(String raw) {
        if (raw == null) return Optional.empty();
        String e = raw.strip();
        int atSign = e.lastIndexOf('@');
        if (e.length() > MAX_SIZE || atSign <= 0 || atSign != e.indexOf('@')) return Optional.empty();
        String local = e.substring(0, atSign);
        String domain = e.substring(atSign + 1).toLowerCase(Locale.ROOT);
        if (!LOCAL.matcher(local).matches() || local.startsWith(".") || local.endsWith(".") || local.contains("..")) {
            return Optional.empty();
        }
        return DOMAIN.matcher(domain).matches() ? Optional.of(local + "@" + domain) : Optional.empty();
    }

    /** Chave de unicidade: o e-mail inteiro em minúsculas. */
    public static String chave(String normalized) {
        return normalized.toLowerCase(Locale.ROOT);
    }
}
