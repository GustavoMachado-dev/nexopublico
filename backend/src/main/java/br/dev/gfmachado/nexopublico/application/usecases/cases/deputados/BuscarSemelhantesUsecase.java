package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.MatrizVotosLegislatura;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Deputados que mais votam igual a um deputado no Plenário (concordância nas votações em comum). */
@Component
public class BuscarSemelhantesUsecase implements Usecase<BuscarSemelhantesUsecase.Pedido, List<AnalisesConsulta.Semelhanca>> {

    /** @param maisDiferentes Ordena do menos para o mais parecido. */
    public record Pedido(int deputadoId, int legislatura, int limite, boolean maisDiferentes) {}

    /** Votações em comum mínimas para a concordância ser considerada. */
    static final int MINIMO_EM_COMUM = 30;

    private final MatrizVotosLegislatura matrizes;

    public BuscarSemelhantesUsecase(MatrizVotosLegislatura matrizes) {
        this.matrizes = matrizes;
    }

    @Override
    public List<AnalisesConsulta.Semelhanca> executar(Pedido p) {
        MatrizVotosLegislatura.BaseDaAnalise dados = matrizes.carregar(p.legislatura());
        MatrizConcordancia matriz = dados.matriz();
        Integer alvo = matriz.indiceDe(p.deputadoId());
        if (alvo == null) throw new RecursoNaoEncontradoException("votos do deputado na legislatura", p.deputadoId());

        List<AnalisesConsulta.Semelhanca> todos = new ArrayList<>();
        for (int i = 0; i < matriz.deputados(); i++) {
            if (i == alvo) continue;
            int comum = matriz.emComum(alvo, i);
            if (comum < MINIMO_EM_COMUM) continue;
            int id = matriz.deputadoNoIndice(i);
            AnalisesConsulta.DeputadoRef info = dados.deputados().get(id);
            todos.add(new AnalisesConsulta.Semelhanca(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    Math.round(1000.0 * matriz.concordaram(alvo, i) / comum) / 1000.0, comum));
        }
        Comparator<AnalisesConsulta.Semelhanca> ordem = Comparator.comparingDouble(AnalisesConsulta.Semelhanca::concordancia);
        todos.sort(p.maisDiferentes() ? ordem : ordem.reversed());
        return todos.subList(0, Math.min(p.limite(), todos.size()));
    }
}
