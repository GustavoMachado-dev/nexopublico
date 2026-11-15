package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;

import java.util.List;
import java.util.Optional;

/** Consultas de deputados. Ids de deputado são os da Câmara. */
public interface DeputyQueryPort {

    Page<DeputyQueries.Listing> listar(DeputyQueries.Filter filtro);

    /** Profile com as métricas na legislatura informada (ou na última do deputado, se null). */
    Optional<DeputyQueries.Profile> perfil(int id, Integer legislatura);

    /** Medians da Câmara (partido null) ou de um partido (sigla atual) na legislatura. */
    DeputyQueries.Medians medianas(int legislatura, String partido);

    /** Valores de cada métrica entre os deputados da legislatura (a base das medianas da Câmara). */
    DeputyQueries.Distribution distribuicao(int legislatura);

    Page<DeputyQueries.Vote> votos(DeputyQueries.VoteFilter filtro);

    Page<DeputyQueries.Authorship> autorias(DeputyQueries.AuthorshipFilter filtro);

    DeputyQueries.Activity atuacao(int id, int legislatura);

    List<DeputyQueries.Mandate> trajetoria(int id);

    boolean existe(int id);
}
