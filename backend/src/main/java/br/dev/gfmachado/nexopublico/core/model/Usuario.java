package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/** Conta de usuário (conta.usuario). O hash da senha não sai do adapter. */
public record Usuario(long id, String email, OffsetDateTime criadoEm, OffsetDateTime ultimaEntrada) {}
