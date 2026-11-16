package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;
import java.util.Optional;

/** Deputy queries. Deputy ids are the Chamber's. */
public interface DeputyQueryPort {

    Page<DeputyQueries.Listing> list(DeputyQueries.Filter filter);

    /** Profile with the metrics for the given legislative term (or the deputy's latest one, if null). */
    Optional<DeputyQueries.Profile> profile(int id, Integer term);

    /** Medians for the Chamber (party null) or for a party (current acronym) in the legislative term. */
    DeputyQueries.Medians medians(int term, String party);

    /** Values of each metric across the deputies of the legislative term (the basis of the Chamber medians). */
    DeputyQueries.Distribution distribution(int term);

    Page<DeputyQueries.Vote> votes(DeputyQueries.VoteFilter filter);

    Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter);

    DeputyQueries.Activity activity(int id, int term);

    List<DeputyQueries.Mandate> trajectory(int id);

    boolean exists(int id);
}
