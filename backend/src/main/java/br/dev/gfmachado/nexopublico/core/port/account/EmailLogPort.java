package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.OffsetDateTime;

/** Log of sent emails ({@code conta.envio_email}), without content: basis for the daily cap and delivery checks. */
public interface EmailLogPort {

    enum Situation { ENVIADO, RECUSADO_TETO, FALHOU }

    void register(Long userId, String kind, Situation situation);

    int sentSince(OffsetDateTime since);

    int deleteBefore(OffsetDateTime beforeTime);
}
