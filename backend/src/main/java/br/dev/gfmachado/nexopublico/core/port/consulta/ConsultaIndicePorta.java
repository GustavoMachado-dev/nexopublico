package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndiceConsulta;

import java.util.List;

/** Páginas de detalhe que o site lista no sitemap (critério de cada tipo no adapter). */
public interface ConsultaIndicePorta {

    IndiceConsulta.Tipo tipo(TipoIndice tipo);

    /** Itens em ordem de id; {@code pagina} começa em 1. */
    List<IndiceConsulta.Item> itens(TipoIndice tipo, int pagina, int itens);
}
