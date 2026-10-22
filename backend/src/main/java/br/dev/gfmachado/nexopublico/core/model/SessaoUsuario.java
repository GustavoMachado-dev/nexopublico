package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Sessão aberta (conta.sessao). O token só existe com quem o recebeu; aqui fica o SHA-256 dele.
 *
 * @param descricao Navegador e sistema, derivados do User-Agent na criação ("Firefox em Linux").
 */
public record SessaoUsuario(byte[] tokenHash, long usuarioId, OffsetDateTime criadaEm, OffsetDateTime expiraEm,
                            String descricao) {}
