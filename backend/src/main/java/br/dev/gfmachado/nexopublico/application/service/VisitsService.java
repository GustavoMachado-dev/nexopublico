package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryOriginsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryVisitsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordVisitUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Counting of visits and file accesses: recording by the site's server and reading of the counts. */
@Service
public class VisitsService {

    private final RecordVisitUsecase register;
    private final RecordFileAccessUsecase recordAccess;
    private final QueryVisitsUsecase runQuery;
    private final QueryOriginsUsecase origins;
    private final VisitCounter counter;

    /** Receives the recording and query use cases of visits and file accesses, and the in-memory counter. */
    public VisitsService(
        RecordVisitUsecase register,
        RecordFileAccessUsecase recordAccess,
        QueryVisitsUsecase runQuery,
        QueryOriginsUsecase origins,
        VisitCounter counter
    ) {
        this.register = register;
        this.recordAccess = recordAccess;
        this.runQuery = runQuery;
        this.origins = origins;
        this.counter = counter;
    }

    /**
     * Records a page view and, if it is the browser's first of the day, a visit. The browser and the origin are
     * written now; the page view and the visit are counted in memory and written in batch (VisitCounter).
     */
    @Transactional(timeout = 5)
    public RecordVisitUsecase.Situation register(RecordVisitUsecase.Input input) {
        RecordVisitUsecase.Situation situation = register.execute(input);

        if (situation != RecordVisitUsecase.Situation.IGNORED_AUTOMATED) {
            counter.register(input.day(), situation == RecordVisitUsecase.Situation.NEW_VISIT);
        }

        return situation;
    }

    /** Counts a file request reported by the site's server; false when it was ignored. */
    @Transactional(timeout = 5)
    public boolean recordAccess(RecordFileAccessUsecase.Input input) {
        return recordAccess.execute(input);
    }

    /**
     * Visit counts (today, week, month, year and total) and the recent origins, read-only. Writes the counts still
     * in memory first, so the reading includes every page view already registered.
     */
    @Transactional(readOnly = true, timeout = 5)
    public VisitsResultDTO runQuery(LocalDate today) {
        counter.flush();

        return new VisitsResultDTO(
            runQuery.execute(today),
            origins.execute(today)
        );
    }
}
