package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.partidos.BuscarPartidoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.partidos.ListarPartidosUsecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Partidos da legislatura; a lista fica em cache até a próxima carga. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class PartidosService {

    private final ListarPartidosUsecase listar;
    private final BuscarPartidoUsecase detalhe;

    public PartidosService(ListarPartidosUsecase listar, BuscarPartidoUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    @Cacheable("partidos")
    public List<PartidosConsulta.Listagem> listar(int legislatura) {
        return listar.executar(legislatura);
    }

    public PartidosConsulta.Detalhe detalhe(int id, int legislatura) {
        return detalhe.executar(new BuscarPartidoUsecase.Pedido(id, legislatura));
    }
}
