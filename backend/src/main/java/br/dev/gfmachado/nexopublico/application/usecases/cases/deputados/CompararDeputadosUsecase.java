package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.dto.consulta.ComparacaoDeputadosDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.MatrizVotosLegislatura;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.DeputadoPorta;
import br.dev.gfmachado.nexopublico.core.port.DespesaPorta;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Compara de 2 a 4 deputados: perfis lado a lado, a concordância de voto entre cada par e, com um ano, os
 * gastos por categoria de cada um (o que antes custava uma consulta completa de gastos por deputado).
 */
@Component
public class CompararDeputadosUsecase implements Usecase<CompararDeputadosUsecase.Pedido, ComparacaoDeputadosDTO> {

    /** @param ano Ano dos gastos; null para não compará-los. */
    public record Pedido(List<Integer> ids, int legislatura, Integer ano) {}

    private final BuscarPerfilDeputadoUsecase perfis;
    private final MatrizVotosLegislatura matrizes;
    private final DeputadoPorta deputados;
    private final DespesaPorta despesas;

    public CompararDeputadosUsecase(BuscarPerfilDeputadoUsecase perfis, MatrizVotosLegislatura matrizes,
                                    DeputadoPorta deputados, DespesaPorta despesas) {
        this.perfis = perfis;
        this.matrizes = matrizes;
        this.deputados = deputados;
        this.despesas = despesas;
    }

    @Override
    public ComparacaoDeputadosDTO executar(Pedido pedido) {
        List<DeputadosConsulta.PerfilComparado> lista = pedido.ids().stream()
                .map(id -> perfis.executar(new BuscarPerfilDeputadoUsecase.Pedido(id, pedido.legislatura())))
                .toList();

        MatrizConcordancia matriz = matrizes.carregar(pedido.legislatura()).matriz();
        List<ComparacaoDeputadosDTO.Par> pares = new ArrayList<>();
        for (int i = 0; i < pedido.ids().size(); i++) {
            for (int j = i + 1; j < pedido.ids().size(); j++) {
                Integer a = matriz.indiceDe(pedido.ids().get(i));
                Integer b = matriz.indiceDe(pedido.ids().get(j));
                int comum = a == null || b == null ? 0 : matriz.emComum(a, b);
                Double concordancia = comum == 0 ? null : Math.round(1000.0 * matriz.concordaram(a, b) / comum) / 1000.0;
                pares.add(new ComparacaoDeputadosDTO.Par(pedido.ids().get(i), pedido.ids().get(j), concordancia, comum));
            }
        }
        return new ComparacaoDeputadosDTO(pedido.legislatura(), lista, pares, pedido.ano(), gastos(pedido));
    }

    /** Totais por categoria, já agregados em leitura.gasto_mensal: uma consulta leve por deputado. */
    private List<ComparacaoDeputadosDTO.Gastos> gastos(Pedido pedido) {
        if (pedido.ano() == null) return List.of();
        return pedido.ids().stream()
                .map(id -> new ComparacaoDeputadosDTO.Gastos(id, deputados.buscarPorIdCamara(id)
                        .map(d -> despesas.totaisPorCategoria(d.id(), pedido.ano(), null))
                        .orElse(List.of())))
                .toList();
    }
}
