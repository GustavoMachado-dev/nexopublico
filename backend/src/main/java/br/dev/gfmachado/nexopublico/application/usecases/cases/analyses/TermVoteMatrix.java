package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Agreement matrix of a legislative term, built once from the Plenary votes and kept in cache
 * (less than 1 MB) until the next data load. Basis of the proximity map, of the "similar" list
 * and of the comparison.
 */
@Component
public class TermVoteMatrix {

    /** Holds the term's agreement matrix and its deputies by Chamber id. */
    public record AnalysisBase(
        AgreementMatrix matrix,
        Map<Integer, AnalysisQueries.DeputyRef> deputies
    ) {}

    private static final Logger log = LoggerFactory.getLogger(TermVoteMatrix.class);

    private final AnalysisQueryPort port;

    /** Uses the analysis queries to read the votes and the deputies of the term. */
    public TermVoteMatrix(AnalysisQueryPort port) {
        this.port = port;
    }

    /**
     * Builds the term's matrix from the Plenary votes and logs how long it took. A deputy listed
     * twice keeps the first entry.
     */
    @Cacheable("matriz-votos")
    public AnalysisBase load(int term) {
        long start = System.nanoTime();
        AgreementMatrix matrix = AgreementMatrix.from(port.plenaryVotes(term));

        Map<Integer, AnalysisQueries.DeputyRef> deputies = (port.deputies(term)
            .stream()
            .collect(
                Collectors.toMap(
                    AnalysisQueries.DeputyRef::id,
                    Function.identity(),
                    (a, b) -> a
                )
            )
        );

        log.info(
            "Vote matrix of legislative term {}: {} in {} ms",
            term,
            matrix,
            (System.nanoTime() - start) / 1_000_000
        );

        return new AnalysisBase(matrix, deputies);
    }
}
