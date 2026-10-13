package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.consulta.VotacaoAnalisadaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes.BuscarVotacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes.ListarVotacoesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Votações: lista e detalhe com coesão e dissidentes. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class VotacoesService {

    private final ListarVotacoesUsecase listar;
    private final BuscarVotacaoUsecase detalhe;

    public VotacoesService(ListarVotacoesUsecase listar, BuscarVotacaoUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Pagina<VotacoesConsulta.Listagem> listar(VotacoesConsulta.Filtro filtro) {
        return listar.executar(filtro);
    }

    public VotacaoAnalisadaDTO detalhe(String id) {
        return detalhe.executar(id);
    }
}
