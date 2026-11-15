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

    private final ActivitySummaryPort summaries;

    public RecalculateYearSummariesUsecase(ActivitySummaryPort summaries) {
        this.summaries = summaries;
    }

    @Override
    public DataLoadResultDTO execute(Integer year) {
        Instant start = Instant.now();
        List<RollCallVote> votes = summaries.rollCallVotes(year);
        List<CaucusVotingGuidance> guidances = summaries.plenaryGuidances(year);

        VotingBehavior behavior = VotingBehaviorCalculation.calculate(votes, guidances);
        summaries.persistBehavior(year, behavior);
        summaries.recalculateAttendanceAndOutput(year);

        int withoutCaucus = behavior.plenaryVotes() - behavior.votesWithCaucus();
        log.info("Resumos de {}: {} votos nominais; no Plenário, {} de {} com a bancada do partido identificada",
                year, votes.size(), behavior.votesWithCaucus(), behavior.plenaryVotes());
        return DataLoadResultDTO.completed(0, "resumos", year, votes.size(), behavior.deputies().size(),
                withoutCaucus, Duration.between(start, Instant.now()));
    }
}
