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
 * Recalculates a year's activity summaries (the spending ones are recalculated by the expense
 * data load):
 *   1. reads the roll-call votes and the Plenary guidance
 *   2. calculates loyalty, alignment and per-party tally in memory (VotingBehaviorCalculation)
 *   3. writes the results
 *   4. recalculates attendance at voting events and meetings and legislative output (SQL)
 */
@Component
public class RecalculateYearSummariesUsecase implements Usecase<Integer, DataLoadResultDTO> {

    private static final Logger log = LoggerFactory.getLogger(RecalculateYearSummariesUsecase.class);

    private final ActivitySummaryPort summaries;

    /** Uses the activity summaries store to read the votes and write the summaries. */
    public RecalculateYearSummariesUsecase(ActivitySummaryPort summaries) {
        this.summaries = summaries;
    }

    /**
     * Recalculates the year's summaries. The result counts the roll-call votes as rows read, the
     * deputies as rows written and the Plenary votes without the party's caucus as rows ignored.
     */
    @Override
    public DataLoadResultDTO execute(Integer year) {
        Instant start = Instant.now();
        List<RollCallVote> votes = summaries.rollCallVotes(year);
        List<CaucusVotingGuidance> guidances = summaries.plenaryGuidances(year);

        VotingBehavior behavior = VotingBehaviorCalculation.calculate(votes, guidances);
        summaries.persistBehavior(year, behavior);
        summaries.recalculateAttendanceAndOutput(year);

        int withoutCaucus = behavior.plenaryVotes() - behavior.votesWithCaucus();

        log.info(
            "Summaries of {}: {} roll-call votes; in the Plenary, {} of {} with the party's caucus identified",
            year,
            votes.size(),
            behavior.votesWithCaucus(),
            behavior.plenaryVotes()
        );

        return DataLoadResultDTO.completed(
            0,
            "resumos",
            year,
            votes.size(),
            behavior.deputies().size(),
            withoutCaucus,
            Duration.between(start, Instant.now())
        );
    }
}
