package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Origin of visits and file accesses over a period (see V7 for the units).
 *
 * @param minPerOrigin Origins with fewer visits than this in the period are summed under "*" (others).
 * @param origins         By kind ('pagina', 'incorporado'), in descending order of visits. '' = direct or
 *                        unknown; '*' = others.
 * @param accesses         By kind ('imagem', 'sitemap', 'feed', 'download') and detail.
 */
public record OriginsAndAccesses(LocalDate start, LocalDate end, int minPerOrigin, List<Origin> origins,
                              List<Access> accesses) {

    public record Origin(String kind, String origin, long visits) {}

    public record Access(String kind, String detail, long requestCount) {}
}
