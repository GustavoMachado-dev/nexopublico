package br.dev.gfmachado.nexopublico.application.dto.consulta;

import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;

import java.util.List;

/**
 * @param pares  Concordância de voto no Plenário entre cada par (null sem votações em comum).
 * @param ano    Ano dos gastos comparados (null quando não pedido).
 * @param gastos Totais por categoria de cada deputado no ano, na ordem dos ids pedidos.
 */
public record ComparacaoDeputadosDTO(int legislatura, List<DeputadosConsulta.PerfilComparado> perfis, List<Par> pares,
                                     Integer ano, List<Gastos> gastos) {

    public record Par(int deputadoA, int deputadoB, Double concordancia, int votacoesEmComum) {}

    public record Gastos(int idCamara, List<GastoCategoria> porCategoria) {}
}
