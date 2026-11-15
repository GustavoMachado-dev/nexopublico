package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.port.query.AnalysisQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.SortedIdSets;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pares de frentes com mais membros em comum (índice de Jaccard), o que revela bancadas temáticas.
 * Compara todos os pares em memória (~320 frentes → ~51 mil pares), com interseção de arrays ordenados.
 */
@Component
public class CalculateFrontOverlapUsecase
        implements Usecase<CalculateFrontOverlapUsecase.Input, List<AnalysisQueries.Overlap>> {

    /** @param minimoMembros ParliamentaryFronts menores que isso ficam de fora (sobreposições pequenas são ruído). */
    public record Input(int legislatura, int minimoMembros, int limite) {}

    private final AnalysisQueryPort port;

    public CalculateFrontOverlapUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    @Override
    public List<AnalysisQueries.Overlap> execute(Input pedido) {
        return calculate(pedido, read(pedido.legislatura()));
    }

    /** Leitura do banco (membros de cada frente), separada do cálculo para não segurar conexão durante a CPU. */
    public List<AnalysisQueries.FrontMembers> read(int legislatura) {
        return port.frontMembers(legislatura);
    }

    /** Cálculo puro de CPU (todos os pares, índice de Jaccard) sobre os dados já lidos; não toca no banco. */
    public List<AnalysisQueries.Overlap> calculate(Input pedido, List<AnalysisQueries.FrontMembers> todas) {
        List<AnalysisQueries.FrontMembers> frentes = todas.stream()
                .filter(f -> f.deputados().length >= pedido.minimoMembros())
                .toList();
        List<AnalysisQueries.Overlap> pairs = new ArrayList<>();
        for (int i = 0; i < frentes.size(); i++) {
            for (int j = i + 1; j < frentes.size(); j++) {
                AnalysisQueries.FrontMembers a = frentes.get(i), b = frentes.get(j);
                int common = SortedIdSets.intersection(a.deputados(), b.deputados());
                if (common == 0) continue;
                double jaccard = (double) common / (a.deputados().length + b.deputados().length - common);
                pairs.add(new AnalysisQueries.Overlap(new Refs.ParliamentaryFrontRef(a.frenteId(), a.titulo()),
                        new Refs.ParliamentaryFrontRef(b.frenteId(), b.titulo()), Math.round(jaccard * 1000) / 1000.0, common,
                        a.deputados().length, b.deputados().length));
            }
        }
        pairs.sort(Comparator.comparingDouble(AnalysisQueries.Overlap::jaccard).reversed());
        return pairs.subList(0, Math.min(pedido.limite(), pairs.size()));
    }
}
