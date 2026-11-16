package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;
import br.dev.gfmachado.nexopublico.core.model.Party;

import java.util.List;

/** Reference data that other data loads need first: legislative terms and parties. */
public interface ReferenceDataPort {

    /** Inserts or updates by legislative term number. @return number of rows persisted. */
    int saveTerms(List<LegislativeTerm> terms);

    /** Inserts or updates by Chamber ID. @return number of rows persisted. */
    int saveParties(List<Party> parties, int loadId);
}
