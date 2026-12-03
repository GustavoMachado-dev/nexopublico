package br.dev.gfmachado.nexopublico.core.model;

import java.time.Duration;

/**
 * Account parameters that come from configuration (see infrastructure/conta/AccountsProperties).
 *
 * @param codesSecret     HMAC secret for verification codes.
 * @param codesInterval   Minimum interval between two codes for the same e-mail.
 * @param emailDailyCap    Sends per day; codes for existing accounts may use up to this cap.
 * @param codesFallbackEmail Share of the cap reserved for the codes of existing accounts, out of reach of
 *                           registration codes and notices.
 * @param siteUrl            Public site address, for the links in e-mails.
 * @param privacyEmail   Contact channel for data subjects (LGPD), cited in the e-mails.
 */
public record AccountParameters(byte[] codesSecret, Duration codesInterval, int emailDailyCap, int codesFallbackEmail,
                              String siteUrl, String privacyEmail) {}
