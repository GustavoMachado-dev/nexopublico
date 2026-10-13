package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.dto.consulta.ComparacaoDeputadosDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.MatrizVotosLegislatura;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Compara de 2 a 4 deputados: perfis lado a lado e a concordância de voto entre cada par. */
@Component
public class CompararDeputadosUsecase implements Usecase<CompararDeputadosUsecase.Pedido, ComparacaoDeputadosDTO> {

    public record Pedido(List<Integer> ids, int legislatura) {}

    private final BuscarPerfilDeputadoUsecase perfis;
    private final MatrizVotosLegislatura matrizes;

    public CompararDeputadosUsecase(BuscarPerfilDeputadoUsecase perfis, MatrizVotosLegislatura matrizes) {
        this.perfis = perfis;
        this.matrizes = matrizes;
    }

    @Override
    public ComparacaoDeputadosDTO executar(Pedido pedido) {
        List<DeputadosConsulta.PerfilComparado> lista = pedido.ids().stream()
                .map(id -> perfis.executar(new BuscarPerfilDeputadoUsecase.Pedido(id, pedido.legislatura())))
                .toList();

        MatrizConcordancia m = matrizes.carregar(pedido.legislatura()).matriz();
        List<ComparacaoDeputadosDTO.Par> pares = new ArrayList<>();
        for (int i = 0; i < pedido.ids().size(); i++) {
            for (int j = i + 1; j < pedido.ids().size(); j++) {
                Integer a = m.indiceDe(pedido.ids().get(i));
                Integer b = m.indiceDe(pedido.ids().get(j));
                int comum = a == null || b == null ? 0 : m.emComum(a, b);
                Double concordancia = comum == 0 ? null : Math.round(1000.0 * m.concordaram(a, b) / comum) / 1000.0;
                pares.add(new ComparacaoDeputadosDTO.Par(pedido.ids().get(i), pedido.ids().get(j), concordancia, comum));
            }
        }
        return new ComparacaoDeputadosDTO(pedido.legislatura(), lista, pares);
    }
}
