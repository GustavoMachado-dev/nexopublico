package br.dev.gfmachado.nexopublico.application.dto.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;

import java.util.List;
import java.util.Map;

/**
 * Detalhe da votação com o que é calculado sobre ela.
 *
 * @param coesao      :: Índice de Rice de cada partido (sigla → 0 a 1); só
 *                    partidos com votos Sim ou Não.
 * @param dissidentes :: Votos diferentes da orientação Sim/Não recebida pelo
 *                    próprio partido.
 */
public record VotacaoAnalisadaDTO(VotacoesConsulta.Detalhe detalhe, Map<String, Double> coesao,
        List<VotacoesConsulta.VotoIndividual> dissidentes) {
}
