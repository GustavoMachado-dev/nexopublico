package br.dev.gfmachado.nexopublico.core.port.conta;

import java.time.OffsetDateTime;

/** Registro dos envios (conta.envio_email), sem o conteúdo: base do teto diário e da investigação de entregas. */
public interface RegistroEmailPorta {

    enum Situacao { ENVIADO, RECUSADO_TETO, FALHOU }

    void registrar(Long usuarioId, String tipo, Situacao situacao);

    int enviadosDesde(OffsetDateTime desde);

    int apagarAntesDe(OffsetDateTime antesDe);
}
