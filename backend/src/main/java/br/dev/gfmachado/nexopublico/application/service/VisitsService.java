package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.QueryOriginsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.QueryVisitsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RecordVisitUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Contagem de visitas e de acessos a arquivos: registro pelo servidor do site e leitura das contagens. */
@Service
public class VisitsService {

    private final RecordVisitUsecase registrar;
    private final RecordFileAccessUsecase registrarAcesso;
    private final QueryVisitsUsecase consultar;
    private final QueryOriginsUsecase origens;

    public VisitsService(RecordVisitUsecase registrar, RecordFileAccessUsecase registrarAcesso,
                          QueryVisitsUsecase consultar, QueryOriginsUsecase origens) {
        this.registrar = registrar;
        this.registrarAcesso = registrarAcesso;
        this.consultar = consultar;
        this.origens = origens;
    }

    @Transactional(timeout = 5)
    public RecordVisitUsecase.Situation registrar(RecordVisitUsecase.Input pedido) {
        return registrar.executar(pedido);
    }

    @Transactional(timeout = 5)
    public boolean registrarAcesso(RecordFileAccessUsecase.Input pedido) {
        return registrarAcesso.executar(pedido);
    }

    @Transactional(readOnly = true, timeout = 5)
    public VisitsResultDTO consultar(LocalDate hoje) {
        return new VisitsResultDTO(consultar.executar(hoje), origens.executar(hoje));
    }
}
