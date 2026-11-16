package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.OffsetDateTime;

/** Sign-in attempts with a wrong password ({@code conta.tentativa_senha}), per account and per IP. */
public interface PasswordAttemptPort {

    /** @param userId null when the email has no account (counted by IP only). */
    void register(Long userId, String ipKey);

    int ofUserSince(long userId, OffsetDateTime since);

    int forIpSince(String ipKey, OffsetDateTime since);

    void clearForUser(long userId);

    int deleteBefore(OffsetDateTime beforeTime);
}
