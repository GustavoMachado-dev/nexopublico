package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaAnalisesPorta;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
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
public class MatrizVotosLegislatura {

    public record BaseDaAnalise(MatrizConcordancia matriz, Map<Integer, AnalisesConsulta.DeputadoRef> deputados) {}

    private static final Logger log = LoggerFactory.getLogger(MatrizVotosLegislatura.class);

    private final ConsultaAnalisesPorta porta;

    public MatrizVotosLegislatura(ConsultaAnalisesPorta porta) {
        this.porta = porta;
    }

    @Cacheable("matriz-votos")
    public BaseDaAnalise carregar(int legislatura) {
        long inicio = System.nanoTime();
        MatrizConcordancia matriz = MatrizConcordancia.de(porta.votosPlenario(legislatura));
        Map<Integer, AnalisesConsulta.DeputadoRef> deputados = porta.deputados(legislatura).stream()
                .collect(Collectors.toMap(AnalisesConsulta.DeputadoRef::id, Function.identity(), (a, b) -> a));
        log.info("Matriz de votos da legislatura {}: {} em {} ms", legislatura, matriz,
                (System.nanoTime() - inicio) / 1_000_000);
        return new BaseDaAnalise(matriz, deputados);
    }
}
