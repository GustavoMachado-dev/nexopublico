package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.OffsetDateTime;

/** Registro dos envios (conta.envio_email), sem o conteúdo: base do teto diário e da investigação de entregas. */
public interface EmailLogPort {

    enum Situation { ENVIADO, RECUSADO_TETO, FALHOU }

    void register(Long userId, String tipo, Situation situacao);

    int sentSince(OffsetDateTime desde);

    int deleteBefore(OffsetDateTime beforeTime);
}
