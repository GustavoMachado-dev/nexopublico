package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;
import br.dev.gfmachado.nexopublico.core.model.DespesaAvaliada;
import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.Pagina;

import java.util.List;

/**
 * Saída de BuscarGastosDeputadoUsecase. Valores em centavos.
 *
 * @param totalLiquido       Total no período (todas as categorias), mesmo com
 *                           filtro de categoria.
 * @param medianaCamaraAnual Mediana do gasto anual dos deputados; null quando
 *                           há filtro de mês
 *                           (não é comparável) ou ainda não calculada.
 *
 * @param porMes             Gasto de cada mês do ano (12 valores), sem o filtro
 *                           de mês: o gráfico mostra o ano
 *                           inteiro e destaca o mês escolhido.
 */
public record GastosDeputadoResultadoDTO(
                DeputadoResumo deputado,
                int ano,
                Integer mes,
                long totalLiquido,
                int lancamentos,
                Long medianaCamaraAnual,
                List<GastoCategoria> porCategoria,
                List<Long> porMes,
                Pagina<DespesaAvaliada> lancamentosPagina) {
}
