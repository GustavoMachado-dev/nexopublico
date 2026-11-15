package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Conta de usuário (conta.usuario). O hash da senha não sai do adapter.
 *
 * @param perfil       Null só em contas criadas antes do perfil (V10): o site o pede na próxima entrada.
 * @param aceiteVersao Versão dos termos aceita (PrivacyPolicy.VERSAO); null em contas anteriores ao registro (V11).
 */
public record User(long id, String email, OffsetDateTime criadoEm, OffsetDateTime ultimaEntrada, UserProfile perfil,
                      String aceiteVersao, OffsetDateTime aceiteEm) {}
