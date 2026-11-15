package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.TermVoteMatrix;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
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
    static final int MINIMO_EM_COMUM = 30;

    private final TermVoteMatrix matrizes;

    public FindSimilarDeputiesUsecase(TermVoteMatrix matrizes) {
        this.matrizes = matrizes;
    }

    @Override
    public List<AnalysisQueries.Similarity> executar(Input p) {
        TermVoteMatrix.AnalysisBase dados = matrizes.carregar(p.legislatura());
        AgreementMatrix matriz = dados.matriz();
        Integer alvo = matriz.indiceDe(p.deputadoId());
        if (alvo == null) throw new ResourceNotFoundException("votos do deputado na legislatura", p.deputadoId());

        List<AnalysisQueries.Similarity> todos = new ArrayList<>();
        for (int i = 0; i < matriz.deputados(); i++) {
            if (i == alvo) continue;
            int comum = matriz.emComum(alvo, i);
            if (comum < MINIMO_EM_COMUM) continue;
            int id = matriz.deputadoNoIndice(i);
            AnalysisQueries.DeputyRef info = dados.deputados().get(id);
            todos.add(new AnalysisQueries.Similarity(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    Math.round(1000.0 * matriz.concordaram(alvo, i) / comum) / 1000.0, comum));
        }
        Comparator<AnalysisQueries.Similarity> ordem = Comparator.comparingDouble(AnalysisQueries.Similarity::concordancia);
        todos.sort(p.maisDiferentes() ? ordem : ordem.reversed());
        return todos.subList(0, Math.min(p.limite(), todos.size()));
    }
}
