package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Órgãos onde as proposições ficam mais tempo paradas: mediana e percentil 90 dos dias de cada passagem
 * encerrada no ano. Por padrão considera só os tipos que podem virar lei.
 */
@Component
public class CalculateBottlenecksUsecase implements Usecase<CalculateBottlenecksUsecase.Input, List<AnalysisQueries.Bottleneck>> {

    public record Input(int ano, List<String> tipos, int minimoPassagens) {}

    static final List<String> DEFAULT_KINDS = List.of("PL", "PLP", "PEC", "MPV", "PDL");

    private final AnalysisQueryPort port;

    public CalculateBottlenecksUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    @Override
    public List<AnalysisQueries.Bottleneck> execute(Input pedido) {
        List<String> tipos = pedido.tipos() == null || pedido.tipos().isEmpty() ? DEFAULT_KINDS : pedido.tipos();
        return port.bottlenecks(pedido.ano(), tipos, pedido.minimoPassagens());
    }
}
