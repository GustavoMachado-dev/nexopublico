package br.dev.gfmachado.nexopublico.application.dto.consulta;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;

import java.util.List;

/**
 * @param pares  :: Concordância de voto no Plenário entre cada par (null semvotações em comum).
 * @param ano    :: Ano dos gastos comparados (null quando não pedido).
 * @param gastos :: Totals por categoria de cada deputado no ano, na ordem dos ids pedidos.
 */
public record DeputyComparisonDTO(int legislatura, List<DeputyQueries.ComparedProfile> perfis,
        List<Pair> pares,
        Integer ano, List<Spending> gastos) {
    public record Pair(int deputadoA, int deputadoB, Double concordancia, int votacoesEmComum) {
    }
    public record Spending(int idCamara, List<CategorySpending> porCategoria) {
    }
}
