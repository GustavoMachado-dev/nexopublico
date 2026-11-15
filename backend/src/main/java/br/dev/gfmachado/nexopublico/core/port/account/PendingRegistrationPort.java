package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Cadastros esperando o código (conta.cadastro_pendente). Um por e-mail; um pedido novo substitui o anterior. */
public interface PendingRegistrationPort {

    record Pending(String emailKey, String email, String passwordHash, UserProfile profile, String acceptanceVersion,
                    OffsetDateTime acceptedAt, byte[] codeHash, int attempts, OffsetDateTime expiresAt) {}

    void save(String emailKey, String email, String passwordHash, UserProfile profile, String acceptanceVersion, byte[] codeHash,
                OffsetDateTime expiresAt);

    Optional<Pending> find(String emailKey);

    void countAttempt(String emailKey);

    void delete(String emailKey);

    int deleteExpiredCodes(OffsetDateTime beforeTime);
}
