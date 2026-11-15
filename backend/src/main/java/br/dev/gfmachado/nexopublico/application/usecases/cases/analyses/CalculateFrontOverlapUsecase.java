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

    /** @param minMembers ParliamentaryFronts menores que isso ficam de fora (sobreposições pequenas são ruído). */
    public record Input(int term, int minMembers, int limit) {}

    private final AnalysisQueryPort port;

    public CalculateFrontOverlapUsecase(AnalysisQueryPort port) {
        this.port = port;
    }

    @Override
    public List<AnalysisQueries.Overlap> execute(Input input) {
        return calculate(input, read(input.term()));
    }

    /** Leitura do banco (membros de cada frente), separada do cálculo para não segurar conexão durante a CPU. */
    public List<AnalysisQueries.FrontMembers> read(int term) {
        return port.frontMembers(term);
    }

    /** Cálculo puro de CPU (todos os pares, índice de Jaccard) sobre os dados já lidos; não toca no banco. */
    public List<AnalysisQueries.Overlap> calculate(Input input, List<AnalysisQueries.FrontMembers> everyOne) {
        List<AnalysisQueries.FrontMembers> fronts = everyOne.stream()
                .filter(f -> f.deputies().length >= input.minMembers())
                .toList();
        List<AnalysisQueries.Overlap> pairs = new ArrayList<>();
        for (int i = 0; i < fronts.size(); i++) {
            for (int j = i + 1; j < fronts.size(); j++) {
                AnalysisQueries.FrontMembers a = fronts.get(i), b = fronts.get(j);
                int common = SortedIdSets.intersection(a.deputies(), b.deputies());
                if (common == 0) continue;
                double jaccard = (double) common / (a.deputies().length + b.deputies().length - common);
                pairs.add(new AnalysisQueries.Overlap(new Refs.ParliamentaryFrontRef(a.frontId(), a.title()),
                        new Refs.ParliamentaryFrontRef(b.frontId(), b.title()), Math.round(jaccard * 1000) / 1000.0, common,
                        a.deputies().length, b.deputies().length));
            }
        }
        pairs.sort(Comparator.comparingDouble(AnalysisQueries.Overlap::jaccard).reversed());
        return pairs.subList(0, Math.min(input.limit(), pairs.size()));
    }
}
