package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;

import java.util.List;
import java.util.Optional;

public interface ConsultaPartidosPorta {

    /** Partidos com deputados na legislatura. */
    List<PartidosConsulta.Listagem> listar(int legislatura);

    Optional<PartidosConsulta.Detalhe> detalhe(int id, int legislatura);
}
