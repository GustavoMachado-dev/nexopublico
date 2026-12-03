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

    /** Receives the recording and query use cases of visits and file accesses. */
    public VisitsService(
        RecordVisitUsecase register,
        RecordFileAccessUsecase recordAccess,
        QueryVisitsUsecase runQuery,
        QueryOriginsUsecase origins
    ) {
        this.register = register;
        this.recordAccess = recordAccess;
        this.runQuery = runQuery;
        this.origins = origins;
    }

    /** Records a page view and, if it is the browser's first of the day, a visit. */
    @Transactional(timeout = 5)
    public RecordVisitUsecase.Situation register(RecordVisitUsecase.Input input) {
        return register.execute(input);
    }

    /** Counts a file request reported by the site's server; false when it was ignored. */
    @Transactional(timeout = 5)
    public boolean recordAccess(RecordFileAccessUsecase.Input input) {
        return recordAccess.execute(input);
    }

    /** Visit counts (today, week, month, year and total) and the recent origins, read-only. */
    @Transactional(readOnly = true, timeout = 5)
    public VisitsResultDTO runQuery(LocalDate today) {
        return new VisitsResultDTO(
            runQuery.execute(today),
            origins.execute(today)
        );
    }
}
