package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryOriginsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.QueryVisitsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordVisitUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Contagem de visitas e de acessos a arquivos: registro pelo servidor do site e leitura das contagens. */
@Service
public class VisitsService {

    private final RecordVisitUsecase register;
    private final RecordFileAccessUsecase recordAccess;
    private final QueryVisitsUsecase runQuery;
    private final QueryOriginsUsecase origins;

    public VisitsService(RecordVisitUsecase register, RecordFileAccessUsecase recordAccess,
                          QueryVisitsUsecase runQuery, QueryOriginsUsecase origins) {
        this.register = register;
        this.recordAccess = recordAccess;
        this.runQuery = runQuery;
        this.origins = origins;
    }

    @Transactional(timeout = 5)
    public RecordVisitUsecase.Situation register(RecordVisitUsecase.Input input) {
        return register.execute(input);
    }

    @Transactional(timeout = 5)
    public boolean recordAccess(RecordFileAccessUsecase.Input input) {
        return recordAccess.execute(input);
    }

    @Transactional(readOnly = true, timeout = 5)
    public VisitsResultDTO runQuery(LocalDate today) {
        return new VisitsResultDTO(runQuery.execute(today), origins.execute(today));
    }
}
