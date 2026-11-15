package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;
import br.dev.gfmachado.nexopublico.core.port.ActivitySummaryPort;
import br.dev.gfmachado.nexopublico.core.rule.VotingBehaviorCalculation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Recalcula os resumos de atividade de um ano (os de gastos são recalculados pela carga de despesas):
 *   1. lê os votos nominais e as orientações do Plenário
 *   2. calcula fidelidade, alinhamento e placar por partido em memória (VotingBehaviorCalculation)
 *   3. grava os resultados
 *   4. recalcula presença em votações e reuniões e produção legislativa (SQL)
 */
@Component
public class RecalculateYearSummariesUsecase implements Usecase<Integer, DataLoadResultDTO> {

    private static final Logger log = LoggerFactory.getLogger(RecalculateYearSummariesUsecase.class);

    private final ActivitySummaryPort resumos;

    public RecalculateYearSummariesUsecase(ActivitySummaryPort resumos) {
        this.resumos = resumos;
    }

    @Override
    public DataLoadResultDTO executar(Integer ano) {
        Instant inicio = Instant.now();
        List<RollCallVote> votos = resumos.votosNominais(ano);
        List<CaucusVotingGuidance> orientacoes = resumos.orientacoesPlenario(ano);

        VotingBehavior comportamento = VotingBehaviorCalculation.calcular(votos, orientacoes);
        resumos.gravarComportamento(ano, comportamento);
        resumos.recalcularPresencaEProducao(ano);

        int semBancada = comportamento.votosPlenario() - comportamento.votosComBancada();
        log.info("Resumos de {}: {} votos nominais; no Plenário, {} de {} com a bancada do partido identificada",
                ano, votos.size(), comportamento.votosComBancada(), comportamento.votosPlenario());
        return DataLoadResultDTO.concluida(0, "resumos", ano, votos.size(), comportamento.deputados().size(),
                semBancada, Duration.between(inicio, Instant.now()));
    }
}
