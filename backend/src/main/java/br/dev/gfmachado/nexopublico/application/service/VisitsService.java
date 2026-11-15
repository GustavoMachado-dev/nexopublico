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
    private final QueryOriginsUsecase origens;

    public VisitsService(RecordVisitUsecase register, RecordFileAccessUsecase recordAccess,
                          QueryVisitsUsecase runQuery, QueryOriginsUsecase origens) {
        this.register = register;
        this.recordAccess = recordAccess;
        this.runQuery = runQuery;
        this.origens = origens;
    }

    @Transactional(timeout = 5)
    public RecordVisitUsecase.Situation register(RecordVisitUsecase.Input pedido) {
        return register.execute(pedido);
    }

    @Transactional(timeout = 5)
    public boolean recordAccess(RecordFileAccessUsecase.Input pedido) {
        return recordAccess.execute(pedido);
    }

    @Transactional(readOnly = true, timeout = 5)
    public VisitsResultDTO runQuery(LocalDate hoje) {
        return new VisitsResultDTO(runQuery.execute(hoje), origens.execute(hoje));
    }
}
