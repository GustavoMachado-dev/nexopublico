package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserSession;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Sessões abertas (conta.sessao), pelo SHA-256 do token. */
public interface SessionPort {

    void criar(byte[] tokenHash, long usuarioId, OffsetDateTime expiraEm, String descricao);

    Optional<UserSession> buscar(byte[] tokenHash);

    void renovar(byte[] tokenHash, OffsetDateTime expiraEm);

    void encerrar(byte[] tokenHash);

    /** Encerra uma sessão do usuário pelo início do hash (o que a lista de sessões mostra); false se não achou. */
    boolean encerrarPorPrefixo(long usuarioId, String prefixoHex);

    void encerrarTodas(long usuarioId);

    List<UserSession> doUsuario(long usuarioId, OffsetDateTime agora);

    int apagarExpiradas(OffsetDateTime antesDe);
}
