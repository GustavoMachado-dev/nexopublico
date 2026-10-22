package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Conta de usuário (conta.usuario). O hash da senha não sai do adapter.
 *
 * @param perfil Null só em contas criadas antes do perfil (V10): o site o pede na próxima visita.
 */
public record Usuario(long id, String email, OffsetDateTime criadoEm, OffsetDateTime ultimaEntrada, PerfilUsuario perfil) {}
