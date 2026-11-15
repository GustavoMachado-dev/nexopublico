package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Origin das visitas e acessos a arquivos num período (ver V7 para as unidades).
 *
 * @param minimoPorOrigem Origens com menos visitas que isto no período aparecem somadas em "*" (outras).
 * @param origens         Por tipo ('pagina', 'incorporado'), em ordem decrescente de visitas. '' = direta ou
 *                        desconhecida; '*' = outras.
 * @param accesses         Por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
 */
public record OriginsAndAccesses(LocalDate inicio, LocalDate fim, int minimoPorOrigem, List<Origin> origens,
                              List<Access> accesses) {

    public record Origin(String tipo, String origem, long visitas) {}

    public record Access(String tipo, String detalhe, long requisicoes) {}
}
