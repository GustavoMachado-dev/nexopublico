package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Conta de usuário (conta.usuario). O hash da senha não sai do adapter.
 *
 * @param perfil       Null só em contas criadas antes do perfil (V10): o site o pede na próxima entrada.
 * @param aceiteVersao Versão dos termos aceita (PoliticaPrivacidade.VERSAO); null em contas anteriores ao registro (V11).
 */
public record Usuario(long id, String email, OffsetDateTime criadoEm, OffsetDateTime ultimaEntrada, PerfilUsuario perfil,
                      String aceiteVersao, OffsetDateTime aceiteEm) {}
