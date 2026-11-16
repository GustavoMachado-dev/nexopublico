package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Personal API key ({@code conta.chave_api}), without the secret.
 *
 * @param prefix Start of the key ("nx_AbCd1234"), so the person can recognize it.
 */
public record ApiKey(long id, String name, String prefix, OffsetDateTime createdAt, OffsetDateTime lastUsed) {}
