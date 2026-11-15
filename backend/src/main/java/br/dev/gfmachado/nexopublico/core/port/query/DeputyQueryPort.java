package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;
import java.util.Optional;

/** Consultas de deputados. Ids de deputado são os da Câmara. */
public interface DeputyQueryPort {

    Page<DeputyQueries.Listing> list(DeputyQueries.Filter filter);

    /** Profile com as métricas na legislatura informada (ou na última do deputado, se null). */
    Optional<DeputyQueries.Profile> perfil(int id, Integer legislatura);

    /** Medians da Câmara (partido null) ou de um partido (sigla atual) na legislatura. */
    DeputyQueries.Medians medians(int legislatura, String partido);

    /** Valores de cada métrica entre os deputados da legislatura (a base das medianas da Câmara). */
    DeputyQueries.Distribution distribution(int legislatura);

    Page<DeputyQueries.Vote> votos(DeputyQueries.VoteFilter filter);

    Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter);

    DeputyQueries.Activity activity(int id, int legislatura);

    List<DeputyQueries.Mandate> trajectory(int id);

    boolean exists(int id);
}
