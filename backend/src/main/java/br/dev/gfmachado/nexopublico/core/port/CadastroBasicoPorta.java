package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.Legislatura;
import br.dev.gfmachado.nexopublico.core.model.Partido;

import java.util.List;

/** Cadastros que outras cargas precisam antes: legislaturas e partidos. */
public interface CadastroBasicoPorta {

    /** Insere ou atualiza pelo número da legislatura. @return quantidade gravada. */
    int salvarLegislaturas(List<Legislatura> legislaturas);

    /** Insere ou atualiza pelo idCamara. @return quantidade gravada. */
    int salvarPartidos(List<Partido> partidos, int cargaId);
}
