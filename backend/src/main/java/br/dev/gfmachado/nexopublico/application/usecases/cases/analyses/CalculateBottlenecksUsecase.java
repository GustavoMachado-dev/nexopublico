package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Legislative bodies where proposals stay stalled the longest: median and 90th percentile of
 * the days of each passage closed in the year. By default, only the types that can become law
 * are considered.
 */
@Component
public class CalculateBottlenecksUsecase implements Usecase<CalculateBottlenecksUsecase.Input, List<AnalysisQueries.Bottleneck>> {

    /**
     * Carries the year, the proposal type acronyms (null or empty for {@link #DEFAULT_KINDS}) and
     * the minimum number of closed passages for a body to be listed.
     */
    public record Input(
        int year,
        List<String> kinds,
        int minPassages
    ) {}

    /** Acronyms of the proposal types that can become law, considered by default. */
    static final List<String> DEFAULT_KINDS = List.of("PL", "PLP", "PEC", "MPV", "PDL");

    private final AnalysisQueryPort port;

    /** Uses the analysis queries to measure the time spent per body. */
    public CalculateBottlenecksUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    /** Falls back to the default types when the request names none. */
    @Override
    public List<AnalysisQueries.Bottleneck> execute(Input input) {
        List<String> kinds = (input.kinds() == null || input.kinds().isEmpty()
            ? DEFAULT_KINDS
            : input.kinds()
        );

        return port.bottlenecks(
            input.year(),
            kinds,
            input.minPassages()
        );
    }
}
