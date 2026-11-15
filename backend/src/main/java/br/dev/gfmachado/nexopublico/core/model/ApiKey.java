package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Chave de API pessoal (conta.chave_api), sem o segredo.
 *
 * @param prefix Início da chave ("nx_AbCd1234"), para a pessoa reconhecê-la.
 */
public record ApiKey(long id, String name, String prefix, OffsetDateTime createdAt, OffsetDateTime lastUsed) {}
