package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;

/** Gravação de uma proposição buscada individualmente na API (fora das cargas em massa). */
public interface StandaloneProposalPort {

    /** Insere ou atualiza a proposição e substitui autores, temas e tramitações, numa transação. */
    void persist(CompleteProposal proposicao, int cargaId);
}
