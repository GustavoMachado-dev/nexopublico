package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Chave de API pessoal (conta.chave_api), sem o segredo.
 *
 * @param prefixo Início da chave ("nx_AbCd1234"), para a pessoa reconhecê-la.
 */
public record ChaveApi(long id, String nome, String prefixo, OffsetDateTime criadaEm, OffsetDateTime ultimoUso) {}
