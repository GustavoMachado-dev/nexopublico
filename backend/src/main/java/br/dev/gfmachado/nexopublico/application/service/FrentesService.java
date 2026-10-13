package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.frentes.BuscarFrenteUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.frentes.ListarFrentesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.FrentesConsulta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Frentes parlamentares. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class FrentesService {

    private final ListarFrentesUsecase listar;
    private final BuscarFrenteUsecase detalhe;

    public FrentesService(ListarFrentesUsecase listar, BuscarFrenteUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Pagina<FrentesConsulta.Listagem> listar(FrentesConsulta.Filtro filtro) {
        return listar.executar(filtro);
    }

    public FrentesConsulta.Detalhe detalhe(int id) {
        return detalhe.executar(new BuscarFrenteUsecase.Pedido(id));
    }
}
