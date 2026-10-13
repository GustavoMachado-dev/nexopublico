package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ProposicaoCompleta;

/** Gravação de uma proposição buscada individualmente na API (fora das cargas em massa). */
public interface ProposicaoAvulsaPorta {

    /** Insere ou atualiza a proposição e substitui autores, temas e tramitações, numa transação. */
    void gravar(ProposicaoCompleta proposicao, int cargaId);
}
