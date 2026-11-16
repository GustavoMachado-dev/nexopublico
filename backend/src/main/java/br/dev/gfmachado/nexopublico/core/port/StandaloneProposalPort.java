package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;

/** Persistence of a legislative proposal fetched individually from the API (outside the bulk data loads). */
public interface StandaloneProposalPort {

    /** Inserts or updates the proposal and replaces its authors, topics and processing steps, in one transaction. */
    void persist(CompleteProposal proposal, int loadId);
}
