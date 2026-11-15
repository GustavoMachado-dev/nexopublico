package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.AnalysisQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Matriz de concordância de uma legislatura, montada uma vez a partir dos votos do Plenário e mantida em
 * cache (menos de 1 MB) até a próxima carga. Base do mapa de proximidade, dos "semelhantes" e da comparação.
 */
@Component
public class TermVoteMatrix {

    public record AnalysisBase(AgreementMatrix matriz, Map<Integer, AnalysisQueries.DeputyRef> deputados) {}

    private static final Logger log = LoggerFactory.getLogger(TermVoteMatrix.class);

    private final AnalysisQueryPort porta;

    public TermVoteMatrix(AnalysisQueryPort porta) {
        this.porta = porta;
    }

    @Cacheable("matriz-votos")
    public AnalysisBase carregar(int legislatura) {
        long inicio = System.nanoTime();
        AgreementMatrix matriz = AgreementMatrix.de(porta.votosPlenario(legislatura));
        Map<Integer, AnalysisQueries.DeputyRef> deputados = porta.deputados(legislatura).stream()
                .collect(Collectors.toMap(AnalysisQueries.DeputyRef::id, Function.identity(), (a, b) -> a));
        log.info("Matriz de votos da legislatura {}: {} em {} ms", legislatura, matriz,
                (System.nanoTime() - inicio) / 1_000_000);
        return new AnalysisBase(matriz, deputados);
    }
}
