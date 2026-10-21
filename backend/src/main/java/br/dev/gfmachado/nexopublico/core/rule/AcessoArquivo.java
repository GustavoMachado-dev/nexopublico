package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Optional;
import java.util.Set;

/**
 * Acessos a arquivos do site que não são páginas: imagens de prévia, sitemaps, feeds e downloads da base. O
 * detalhe de cada tipo vem de um conjunto finito, para que valores enviados pelo cliente não criem linhas
 * novas na contagem.
 *
 * <ul>
 *   <li>imagem e sitemap: a plataforma, deduzida do User-Agent (PlataformaPreVisualizacao);</li>
 *   <li>feed: qual feed ({@link #FEEDS});</li>
 *   <li>download: o conjunto da base, validado por quem registra.</li>
 * </ul>
 */
public final class AcessoArquivo {

    public static final Set<String> TIPOS_DO_SITE = Set.of("imagem", "sitemap", "feed");
    public static final Set<String> FEEDS = Set.of("votacoes", "deputado", "tema");

    private AcessoArquivo() {}

    /** Detalhe de um acesso informado pelo servidor do site; vazio se o tipo ou o detalhe não for aceito. */
    public static Optional<String> detalhe(String tipo, String detalhe, String userAgent) {
        if (tipo == null) return Optional.empty();
        return switch (tipo) {
            case "imagem", "sitemap" -> Optional.of(PlataformaPreVisualizacao.de(userAgent));
            case "feed" -> Optional.ofNullable(detalhe).filter(FEEDS::contains);
            default -> Optional.empty();
        };
    }
}
