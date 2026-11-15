package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.OffsetDateTime;

/** Tentativas de entrada com senha errada (conta.tentativa_senha), por conta e por IP. */
public interface PasswordAttemptPort {

    /** @param usuarioId null quando o e-mail não tem conta (conta só por IP). */
    void registrar(Long usuarioId, String chaveIp);

    int doUsuarioDesde(long usuarioId, OffsetDateTime desde);

    int doIpDesde(String chaveIp, OffsetDateTime desde);

    void limparDoUsuario(long usuarioId);

    int apagarAntesDe(OffsetDateTime antesDe);
}
