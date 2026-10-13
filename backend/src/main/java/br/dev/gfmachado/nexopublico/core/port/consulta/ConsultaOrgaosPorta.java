package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;

import java.util.Optional;

public interface ConsultaOrgaosPorta {

    Pagina<OrgaosConsulta.Listagem> listar(OrgaosConsulta.Filtro filtro);

    Optional<OrgaosConsulta.Detalhe> detalhe(int id, int ano);

    Pagina<OrgaosConsulta.Evento> eventos(OrgaosConsulta.FiltroEventos filtro);
}
