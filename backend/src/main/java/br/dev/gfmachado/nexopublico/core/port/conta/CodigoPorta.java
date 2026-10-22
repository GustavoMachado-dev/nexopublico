package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Códigos de verificação de contas existentes (conta.codigo): recuperação, troca de e-mail, exclusão. */
public interface CodigoPorta {

    record Codigo(long id, long usuarioId, FinalidadeCodigo finalidade, byte[] codigoHash, String dado, int tentativas,
                  OffsetDateTime expiraEm) {}

    /** Grava um código novo e invalida os anteriores da mesma finalidade. */
    void criar(long usuarioId, FinalidadeCodigo finalidade, byte[] codigoHash, String dado, OffsetDateTime expiraEm);

    /** O código vigente (não usado, não expirado em {@code agora}). */
    Optional<Codigo> vigente(long usuarioId, FinalidadeCodigo finalidade, OffsetDateTime agora);

    void contarTentativa(long id);

    void usar(long id);

    int apagarExpirados(OffsetDateTime antesDe);
}
