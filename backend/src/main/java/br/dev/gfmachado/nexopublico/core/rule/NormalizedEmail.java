package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Email normalization for registration: no leading/trailing whitespace and the domain in lowercase. The local part
 * is kept as typed (some providers are case-sensitive); uniqueness compares {@link #key} (all lowercase), matching
 * the unique index of {@code conta.usuario}.
 *
 * Validation checks format, not existence: only the code sent proves the address belongs to whoever typed it.
 */
public final class NormalizedEmail {

    private static final int MAX_SIZE = 254;
    private static final Pattern LOCAL = Pattern.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}");
    private static final Pattern DOMAIN = Pattern.compile(
            "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");

    private NormalizedEmail() {}

    /** Normalized email (trimmed, domain in lowercase), or empty when the format is invalid. */
    public static Optional<String> from(String raw) {
        if (raw == null) return Optional.empty();

        /** Within the maximum size, with a single "@" that is not the first character. */
        String e = raw.strip();
        int atSign = e.lastIndexOf('@');
        if (e.length() > MAX_SIZE || atSign <= 0 || atSign != e.indexOf('@')) return Optional.empty();

        /** Local part as typed; domain in lowercase. */
        String local = e.substring(0, atSign);
        String domain = e.substring(atSign + 1).toLowerCase(Locale.ROOT);

        /** Local part: allowed characters, no dot at either end and no "..". */
        if (!LOCAL.matcher(local).matches() || local.startsWith(".") || local.endsWith(".") || local.contains("..")) {
            return Optional.empty();
        }

        return DOMAIN.matcher(domain).matches() ? Optional.of(local + "@" + domain) : Optional.empty();
    }

    /** Uniqueness key: the whole email in lowercase. */
    public static String key(String normalized) {
        return normalized.toLowerCase(Locale.ROOT);
    }
}
