package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes.BuscarProposicaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes.ListarProposicoesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Busca e detalhe de proposições. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class ProposicoesService {

    private final ListarProposicoesUsecase listar;
    private final BuscarProposicaoUsecase detalhe;

    public ProposicoesService(ListarProposicoesUsecase listar, BuscarProposicaoUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Pagina<ProposicoesConsulta.Listagem> listar(ProposicoesConsulta.Filtro filtro) {
        return listar.executar(filtro);
    }

    /** @param cliente Chave do IP de quem pediu, para o limite de pedidos à Câmara; null se desconhecido. */
    public ProposicoesConsulta.Detalhe detalhe(int id, String cliente) {
        return detalhe.executar(new BuscarProposicaoUsecase.Pedido(id, cliente));
    }
}
