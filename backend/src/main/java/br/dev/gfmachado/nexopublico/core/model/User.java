package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Conta de usuário (conta.usuario). O hash da senha não sai do adapter.
 *
 * @param profile       Null só em contas criadas antes do perfil (V10): o site o pede na próxima entrada.
 * @param acceptanceVersion Versão dos termos aceita (PrivacyPolicy.VERSAO); null em contas anteriores ao registro (V11).
 */
public record User(long id, String email, OffsetDateTime createdOn, OffsetDateTime lastSignIn, UserProfile profile,
                      String acceptanceVersion, OffsetDateTime acceptedAt) {}
