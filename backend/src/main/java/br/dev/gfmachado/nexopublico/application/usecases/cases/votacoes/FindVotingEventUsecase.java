package br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes;

import br.dev.gfmachado.nexopublico.application.dto.consulta.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotingEventQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.VotingEventQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.VotingCohesion;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Detail de uma votação:
 *   1. placar, orientações, placar por partido e votos individuais (banco)
 *   2. coesão de cada partido (índice de Rice)
 *   3. dissidentes: quem votou diferente da orientação Sim/Não do próprio partido
 */
@Component
public class FindVotingEventUsecase implements Usecase<String, AnalyzedVotingEventDTO> {

    private static final Set<String> VOTOS_CONTADOS = Set.of("Sim", "Não", "Abstenção", "Obstrução");

    private final VotingEventQueryPort porta;

    public FindVotingEventUsecase(VotingEventQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public AnalyzedVotingEventDTO executar(String id) {
        VotingEventQueries.Detail d = porta.detalhe(id)
                .orElseThrow(() -> new ResourceNotFoundException("votação", id));

        Map<String, Double> coesao = new LinkedHashMap<>();
        Map<String, String> orientacaoDoPartido = new LinkedHashMap<>();
        for (VotingEventQueries.PartyVoteTally p : d.partidos()) {
            Double rice = VotingCohesion.rice(p.sim(), p.nao());
            if (rice != null) coesao.put(p.sigla(), rice);
            if ("Sim".equals(p.orientacao()) || "Não".equals(p.orientacao())) {
                orientacaoDoPartido.put(p.sigla(), p.orientacao());
            }
        }

        List<VotingEventQueries.IndividualVote> dissidentes = d.votos().stream()
                .filter(v -> VOTOS_CONTADOS.contains(v.voto()))
                .filter(v -> {
                    String orientacao = orientacaoDoPartido.get(v.partido());
                    return orientacao != null && !orientacao.equals(v.voto());
                })
                .toList();
        return new AnalyzedVotingEventDTO(d, coesao, dissidentes);
    }
}
