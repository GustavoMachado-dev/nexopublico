package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.ApiKey;

import java.util.List;
import java.util.Optional;

/** Chaves de API pessoais (conta.chave_api). */
public interface ApiKeyPort {

    long create(long userId, String nome, String prefixo, byte[] hash);

    /** Chaves ativas da conta, da mais recente para a mais antiga. */
    List<ApiKey> allActive(long userId);

    /** Revoga uma chave ativa da própria conta; false se não há. */
    boolean revoke(long userId, long id);

    /** Id da chave ativa com este hash. */
    Optional<Long> activeByHash(byte[] hash);

    void recordUsage(long id);
}
