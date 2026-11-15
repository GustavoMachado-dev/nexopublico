package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;
import java.util.Optional;

/** Consultas de deputados. Ids de deputado são os da Câmara. */
public interface DeputyQueryPort {

    Page<DeputyQueries.Listing> list(DeputyQueries.Filter filter);

    /** Profile com as métricas na legislatura informada (ou na última do deputado, se null). */
    Optional<DeputyQueries.Profile> profile(int id, Integer term);

    /** Medians da Câmara (partido null) ou de um partido (sigla atual) na legislatura. */
    DeputyQueries.Medians medians(int term, String party);

    /** Valores de cada métrica entre os deputados da legislatura (a base das medianas da Câmara). */
    DeputyQueries.Distribution distribution(int term);

    Page<DeputyQueries.Vote> votes(DeputyQueries.VoteFilter filter);

    Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter);

    DeputyQueries.Activity activity(int id, int term);

    List<DeputyQueries.Mandate> trajectory(int id);

    boolean exists(int id);
}
