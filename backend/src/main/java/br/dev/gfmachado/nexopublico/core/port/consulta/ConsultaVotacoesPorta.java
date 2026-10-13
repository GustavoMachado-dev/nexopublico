package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;

import java.util.Optional;

public interface ConsultaVotacoesPorta {

    Pagina<VotacoesConsulta.Listagem> listar(VotacoesConsulta.Filtro filtro);

    /** @param id Id da Câmara, ex.: "2313792-92". */
    Optional<VotacoesConsulta.Detalhe> detalhe(String id);
}
