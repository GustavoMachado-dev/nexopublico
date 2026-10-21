package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Origem das visitas e acessos a arquivos num período (ver V7 para as unidades).
 *
 * @param minimoPorOrigem Origens com menos visitas que isto no período aparecem somadas em "*" (outras).
 * @param origens         Por tipo ('pagina', 'incorporado'), em ordem decrescente de visitas. '' = direta ou
 *                        desconhecida; '*' = outras.
 * @param acessos         Por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
 */
public record OrigensEAcessos(LocalDate inicio, LocalDate fim, int minimoPorOrigem, List<Origem> origens,
                              List<Acesso> acessos) {

    public record Origem(String tipo, String origem, long visitas) {}

    public record Acesso(String tipo, String detalhe, long requisicoes) {}
}
