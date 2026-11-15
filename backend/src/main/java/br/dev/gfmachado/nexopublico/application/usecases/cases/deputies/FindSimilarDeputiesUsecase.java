package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.TermVoteMatrix;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.rule.AgreementMatrix;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Deputies que mais votam igual a um deputado no Plenário (concordância nas votações em comum). */
@Component
public class FindSimilarDeputiesUsecase implements Usecase<FindSimilarDeputiesUsecase.Input, List<AnalysisQueries.Similarity>> {

    /** @param maisDiferentes Ordena do menos para o mais parecido. */
    public record Input(int deputadoId, int legislatura, int limite, boolean maisDiferentes) {}

    /** Votações em comum mínimas para a concordância ser considerada. */
    static final int MIN_IN_COMMON = 30;

    private final TermVoteMatrix matrices;

    public FindSimilarDeputiesUsecase(TermVoteMatrix matrices) {
        this.matrices = matrices;
    }

    @Override
    public List<AnalysisQueries.Similarity> execute(Input p) {
        TermVoteMatrix.AnalysisBase dados = matrices.load(p.legislatura());
        AgreementMatrix matrix = dados.matrix();
        Integer alvo = matrix.indexOf(p.deputadoId());
        if (alvo == null) throw new ResourceNotFoundException("votos do deputado na legislatura", p.deputadoId());

        List<AnalysisQueries.Similarity> all = new ArrayList<>();
        for (int i = 0; i < matrix.deputados(); i++) {
            if (i == alvo) continue;
            int common = matrix.inCommon(alvo, i);
            if (common < MIN_IN_COMMON) continue;
            int id = matrix.deputyInIndex(i);
            AnalysisQueries.DeputyRef info = dados.deputados().get(id);
            all.add(new AnalysisQueries.Similarity(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    Math.round(1000.0 * matrix.agreed(alvo, i) / common) / 1000.0, common));
        }
        Comparator<AnalysisQueries.Similarity> ordem = Comparator.comparingDouble(AnalysisQueries.Similarity::concordancia);
        all.sort(p.maisDiferentes() ? ordem : ordem.reversed());
        return all.subList(0, Math.min(p.limite(), all.size()));
    }
}
