package br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes;

import br.dev.gfmachado.nexopublico.application.dto.consulta.VotacaoAnalisadaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaVotacoesPorta;
import br.dev.gfmachado.nexopublico.core.rule.Coesao;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Detalhe de uma votação:
 *   1. placar, orientações, placar por partido e votos individuais (banco)
 *   2. coesão de cada partido (índice de Rice)
 *   3. dissidentes: quem votou diferente da orientação Sim/Não do próprio partido
 */
@Component
public class BuscarVotacaoUsecase implements Usecase<String, VotacaoAnalisadaDTO> {

    private static final Set<String> VOTOS_CONTADOS = Set.of("Sim", "Não", "Abstenção", "Obstrução");

    private final ConsultaVotacoesPorta porta;

    public BuscarVotacaoUsecase(ConsultaVotacoesPorta porta) {
        this.porta = porta;
    }

    @Override
    public VotacaoAnalisadaDTO executar(String id) {
        VotacoesConsulta.Detalhe d = porta.detalhe(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("votação", id));

        Map<String, Double> coesao = new LinkedHashMap<>();
        Map<String, String> orientacaoDoPartido = new LinkedHashMap<>();
        for (VotacoesConsulta.PlacarPartido p : d.partidos()) {
            Double rice = Coesao.rice(p.sim(), p.nao());
            if (rice != null) coesao.put(p.sigla(), rice);
            if ("Sim".equals(p.orientacao()) || "Não".equals(p.orientacao())) {
                orientacaoDoPartido.put(p.sigla(), p.orientacao());
            }
        }

        List<VotacoesConsulta.VotoIndividual> dissidentes = d.votos().stream()
                .filter(v -> VOTOS_CONTADOS.contains(v.voto()))
                .filter(v -> {
                    String orientacao = orientacaoDoPartido.get(v.partido());
                    return orientacao != null && !orientacao.equals(v.voto());
                })
                .toList();
        return new VotacaoAnalisadaDTO(d, coesao, dissidentes);
    }
}
