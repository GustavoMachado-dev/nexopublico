package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Origin das visitas e acessos a arquivos num período (ver V7 para as unidades).
 *
 * @param minPerOrigin Origens com menos visitas que isto no período aparecem somadas em "*" (outras).
 * @param origins         Por tipo ('pagina', 'incorporado'), em ordem decrescente de visitas. '' = direta ou
 *                        desconhecida; '*' = outras.
 * @param accesses         Por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
 */
public record OriginsAndAccesses(LocalDate start, LocalDate end, int minPerOrigin, List<Origin> origins,
                              List<Access> accesses) {

    public record Origin(String kind, String origin, long visits) {}

    public record Access(String kind, String detail, long requestCount) {}
}
