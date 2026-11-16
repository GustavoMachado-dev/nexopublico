package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * User account ({@code conta.usuario}). The password hash never leaves the adapter.
 *
 * @param profile       Null only for accounts created before profiles existed (V10): the site asks for it at the
 *                      next sign-in.
 * @param acceptanceVersion Accepted terms version (PrivacyPolicy.VERSION); null for accounts created before
 *                          acceptance was recorded (V11).
 */
public record User(long id, String email, OffsetDateTime createdOn, OffsetDateTime lastSignIn, UserProfile profile,
                      String acceptanceVersion, OffsetDateTime acceptedAt) {}
