package br.dev.gfmachado.nexopublico.infrastructure.account;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * User accounts (prefix "nexopublico.contas"). See docs/spec-contas-ia-infra.md.
 *
 * @param enabled             Turns on the /interno/conta routes. When off, the site stays as it was before accounts.
 * @param codesSecret         HMAC secret for the verification codes (32 random bytes, in base64 or text).
 *                            Required when accounts are enabled.
 * @param codesInterval       Minimum interval between two codes for the same e-mail.
 * @param senderEmail         Sender of the e-mails, e.g. "NexoPúblico <nao-responda@nexopub.gfmachado.dev.br>".
 * @param emailDailyCap       Sends per day (UTC), below the e-mail service's free plan. Codes for existing accounts
 *                            may use up to the cap; registration codes and notices, up to the cap minus
 *                            {@code emailReservaCodigos}.
 * @param codesFallbackEmail  Part of the cap reserved for the codes of existing accounts (recovery, e-mail change,
 *                            deletion), out of reach of a wave of registrations.
 * @param checkLeakedPassword Query Pwned Passwords on registration and on password change.
 * @param siteUrl             Public address of the site, for the links in the e-mails.
 * @param privacyEmail        Contact channel for data subjects (LGPD), mentioned in the e-mails.
 */
@ConfigurationProperties("nexopublico.contas")
public record AccountsProperties(
        @Name("habilitado") @DefaultValue("false") boolean enabled,
        @Name("segredoCodigos") String codesSecret,
        @Name("intervaloCodigos") @DefaultValue("60s") java.time.Duration codesInterval,
        @Name("emailRemetente") @DefaultValue("NexoPúblico <nao-responda@localhost>") String senderEmail,
        @Name("emailTetoDiario") @DefaultValue("250") int emailDailyCap,
        @Name("emailReservaCodigos") @DefaultValue("50") int codesFallbackEmail,
        @Name("verificarSenhaVazada") @DefaultValue("true") boolean checkLeakedPassword,
        @DefaultValue("http://localhost:3000") String siteUrl,
        @DefaultValue("privacidade@gfmachado.dev.br") String privacyEmail
) {}
