package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Legislative bodies where proposals stay stalled the longest: median and 90th percentile of the days of each
 * passage closed in the year. By default considers only the types that can become law.
 */
@Component
public class CalculateBottlenecksUsecase implements Usecase<CalculateBottlenecksUsecase.Input, List<AnalysisQueries.Bottleneck>> {

    public record Input(int year, List<String> kinds, int minPassages) {}

    static final List<String> DEFAULT_KINDS = List.of("PL", "PLP", "PEC", "MPV", "PDL");

    private final AnalysisQueryPort port;

    public CalculateBottlenecksUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    @Override
    public List<AnalysisQueries.Bottleneck> execute(Input input) {
        List<String> kinds = input.kinds() == null || input.kinds().isEmpty() ? DEFAULT_KINDS : input.kinds();
        return port.bottlenecks(input.year(), kinds, input.minPassages());
    }
}
