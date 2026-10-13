package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;

import java.util.Optional;

public interface ConsultaProposicoesPorta {

    Pagina<ProposicoesConsulta.Listagem> listar(ProposicoesConsulta.Filtro filtro);

    Optional<ProposicoesConsulta.Detalhe> detalhe(int id);
}
