package br.dev.gfmachado.nexopublico.application.dto.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;

import java.util.List;

/**
 * @param pares Concordância de voto no Plenário entre cada par (null sem votações em comum).
 */
public record ComparacaoDeputadosDTO(int legislatura, List<DeputadosConsulta.PerfilComparado> perfis, List<Par> pares) {

    public record Par(int deputadoA, int deputadoB, Double concordancia, int votacoesEmComum) {}
}
