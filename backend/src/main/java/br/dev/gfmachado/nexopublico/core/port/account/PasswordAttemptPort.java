package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.OffsetDateTime;

/** Tentativas de entrada com senha errada (conta.tentativa_senha), por conta e por IP. */
public interface PasswordAttemptPort {

    /** @param userId null quando o e-mail não tem conta (conta só por IP). */
    void register(Long userId, String ipKey);

    int ofUserSince(long userId, OffsetDateTime since);

    int forIpSince(String ipKey, OffsetDateTime since);

    void clearForUser(long userId);

    int deleteBefore(OffsetDateTime beforeTime);
}
