package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.AnalysisQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Órgãos onde as proposições ficam mais tempo paradas: mediana e percentil 90 dos dias de cada passagem
 * encerrada no ano. Por padrão considera só os tipos que podem virar lei.
 */
@Component
public class CalculateBottlenecksUsecase implements Usecase<CalculateBottlenecksUsecase.Input, List<AnalysisQueries.Bottleneck>> {

    public record Input(int ano, List<String> tipos, int minimoPassagens) {}

    static final List<String> TIPOS_PADRAO = List.of("PL", "PLP", "PEC", "MPV", "PDL");

    private final AnalysisQueryPort porta;

    public CalculateBottlenecksUsecase(AnalysisQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public List<AnalysisQueries.Bottleneck> executar(Input pedido) {
        List<String> tipos = pedido.tipos() == null || pedido.tipos().isEmpty() ? TIPOS_PADRAO : pedido.tipos();
        return porta.gargalos(pedido.ano(), tipos, pedido.minimoPassagens());
    }
}
