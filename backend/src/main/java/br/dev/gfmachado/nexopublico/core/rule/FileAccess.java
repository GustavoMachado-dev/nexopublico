package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Optional;
import java.util.Set;

/**
 * Accesses to site files that are not pages: preview images, sitemaps, feeds and dataset downloads. The detail
 * of each kind comes from a finite set, so that values sent by the client do not create new rows in the
 * count.
 *
 * <ul>
 *   <li>{@code imagem} and {@code sitemap}: the platform, inferred from the User-Agent (PreviewPlatform);</li>
 *   <li>{@code feed}: which feed ({@link #FEEDS});</li>
 *   <li>{@code download}: the dataset, validated by the caller that records it.</li>
 * </ul>
 */
public final class FileAccess {

    public static final Set<String> SITE_KINDS = Set.of("imagem", "sitemap", "feed");
    public static final Set<String> FEEDS = Set.of("votacoes", "deputado", "tema");

    private FileAccess() {}

    /** Detail of an access reported by the site server; empty if the kind or the detail is not accepted. */
    public static Optional<String> detail(String kind, String detail, String userAgent) {
        if (kind == null) return Optional.empty();
        return switch (kind) {
            case "imagem", "sitemap" -> Optional.of(PreviewPlatform.from(userAgent));
            case "feed" -> Optional.ofNullable(detail).filter(FEEDS::contains);
            default -> Optional.empty();
        };
    }
}
