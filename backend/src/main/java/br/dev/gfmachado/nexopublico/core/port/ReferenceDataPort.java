package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;
import br.dev.gfmachado.nexopublico.core.model.Party;

import java.util.List;

/** Cadastros que outras cargas precisam antes: legislaturas e partidos. */
public interface ReferenceDataPort {

    /** Insere ou atualiza pelo número da legislatura. @return quantidade gravada. */
    int salvarLegislaturas(List<LegislativeTerm> legislaturas);

    /** Insere ou atualiza pelo idCamara. @return quantidade gravada. */
    int salvarPartidos(List<Party> partidos, int cargaId);
}
