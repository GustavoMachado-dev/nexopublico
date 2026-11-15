package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Sessão aberta (conta.sessao). O token só existe com quem o recebeu; aqui fica o SHA-256 dele.
 *
 * @param description Navegador e sistema, derivados do User-Agent na criação ("Firefox em Linux").
 */
public record UserSession(byte[] tokenHash, long userId, OffsetDateTime createdAt, OffsetDateTime expiresAt,
                            String description) {}
