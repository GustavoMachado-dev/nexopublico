package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.ChaveApi;

import java.util.List;
import java.util.Optional;

/** Chaves de API pessoais (conta.chave_api). */
public interface ChaveApiPorta {

    long criar(long usuarioId, String nome, String prefixo, byte[] hash);

    /** Chaves ativas da conta, da mais recente para a mais antiga. */
    List<ChaveApi> ativas(long usuarioId);

    /** Revoga uma chave ativa da própria conta; false se não há. */
    boolean revogar(long usuarioId, long id);

    /** Id da chave ativa com este hash. */
    Optional<Long> ativaPorHash(byte[] hash);

    void registrarUso(long id);
}
