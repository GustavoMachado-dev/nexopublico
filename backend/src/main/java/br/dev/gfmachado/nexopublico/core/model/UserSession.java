package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Open session ({@code conta.sessao}). Only the recipient holds the token; this stores its SHA-256.
 *
 * @param description Browser and OS, derived from the User-Agent at creation ("Firefox em Linux").
 */
public record UserSession(byte[] tokenHash, long userId, OffsetDateTime createdAt, OffsetDateTime expiresAt,
                            String description) {}
