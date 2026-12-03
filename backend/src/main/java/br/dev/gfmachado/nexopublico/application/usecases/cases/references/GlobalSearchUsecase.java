package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Single header search: deputies, legislative proposals (by text or by identification, e.g.
 * "PL 1234/2024"), parties, legislative bodies, fronts and suppliers. Texts shorter than 2
 * characters search for nothing.
 */
@Component
public class GlobalSearchUsecase implements Usecase<GlobalSearchUsecase.Input, ReferenceQueries.GlobalSearch> {

    /** Carries the search text, possibly null, and the maximum number of results of each kind. */
    public record Input(
        String text,
        int limit
    ) {}

    /** Shortest text, after stripping, that is searched. */
    static final int MIN = 2;

    private final ReferencesQueryPort port;

    /** Uses the reference queries to search. */
    public GlobalSearchUsecase(ReferencesQueryPort port) {
        this.port = port;
    }

    /** Searches the stripped text; a missing or too short text gets every list empty. */
    @Override
    public ReferenceQueries.GlobalSearch execute(Input input) {
        if (input.text() == null || input.text().strip().length() < MIN) {
            return new ReferenceQueries.GlobalSearch(
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
            );
        }

        return port.search(input.text().strip(), input.limit());
    }
}
