package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;

/** Chamada leve à Câmara para saber se ela responde no formato esperado. Nunca lança: a falha vira resultado. */
public interface SondaFontePorta {

    VerificacaoFonte sondar(VerificacaoFonte.Alvo alvo);
}
