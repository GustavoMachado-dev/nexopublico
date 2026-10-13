package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.FrentesConsulta;

import java.util.Optional;

public interface ConsultaFrentesPorta {

    Pagina<FrentesConsulta.Listagem> listar(FrentesConsulta.Filtro filtro);

    Optional<FrentesConsulta.Detalhe> detalhe(int id);
}
