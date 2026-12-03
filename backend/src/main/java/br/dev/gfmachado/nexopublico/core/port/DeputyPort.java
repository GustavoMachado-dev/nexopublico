package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;

import java.util.Optional;

/** Port to the deputies: lookup by the Chamber's id, for the use cases that start from a URL id. */
public interface DeputyPort {

    Optional<DeputySummary> findByChamberId(int chamberId);
}
