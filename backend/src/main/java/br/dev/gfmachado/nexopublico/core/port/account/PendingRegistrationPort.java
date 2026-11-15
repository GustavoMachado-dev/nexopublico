package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Cadastros esperando o código (conta.cadastro_pendente). Um por e-mail; um pedido novo substitui o anterior. */
public interface PendingRegistrationPort {

    record Pending(String chaveEmail, String email, String senhaHash, UserProfile perfil, String aceiteVersao,
                    OffsetDateTime aceiteEm, byte[] codigoHash, int tentativas, OffsetDateTime expiraEm) {}

    void salvar(String chaveEmail, String email, String senhaHash, UserProfile perfil, String aceiteVersao, byte[] codigoHash,
                OffsetDateTime expiraEm);

    Optional<Pending> buscar(String chaveEmail);

    void contarTentativa(String chaveEmail);

    void apagar(String chaveEmail);

    int apagarExpirados(OffsetDateTime antesDe);
}
