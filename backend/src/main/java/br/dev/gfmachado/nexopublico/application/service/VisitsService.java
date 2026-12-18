package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryOriginsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryVisitsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordVisitUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

/** Counting of visits and file accesses: recording by the site's server and reading of the counts. */
@Service
public class VisitsService {

    private final RecordVisitUsecase register;
    private final RecordFileAccessUsecase recordAccess;
    private final QueryVisitsUsecase runQuery;
    private final QueryOriginsUsecase origins;
    private final VisitCounter counter;

    /** Read-only transaction of up to 5 s around the reading of the counts, opened after the flush. */
    private final TransactionTemplate reading;

    /**
     * Receives the recording and query use cases of visits and file accesses, the in-memory counter and the
     * transaction manager of the reading.
     */
    public VisitsService(
        RecordVisitUsecase register,
        RecordFileAccessUsecase recordAccess,
        QueryVisitsUsecase runQuery,
        QueryOriginsUsecase origins,
        VisitCounter counter,
        PlatformTransactionManager transactions
    ) {
        this.register = register;
        this.recordAccess = recordAccess;
        this.runQuery = runQuery;
        this.origins = origins;
        this.counter = counter;
        this.reading = new TransactionTemplate(transactions);
        this.reading.setReadOnly(true);
        this.reading.setTimeout(5);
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
     *
     * The flush runs before the read-only transaction opens. Inside it, readings waiting for a flush in progress
     * held every connection of the pool while the flush waited for one of its own, until the pool's timeout.
     */
    public VisitsResultDTO runQuery(LocalDate today) {
        counter.flush();

        return reading.execute(
            status -> new VisitsResultDTO(
                runQuery.execute(today),
                origins.execute(today)
            )
        );
    }
}
