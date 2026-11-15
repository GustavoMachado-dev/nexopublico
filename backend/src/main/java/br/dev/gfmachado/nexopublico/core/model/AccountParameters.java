package br.dev.gfmachado.nexopublico.core.model;

import java.time.Duration;

/**
 * Parâmetros das contas que vêm da configuração (ver infrastructure/conta/AccountsProperties).
 *
 * @param codesSecret     Segredo do HMAC dos códigos de verificação.
 * @param codesInterval   Intervalo mínimo entre dois códigos para o mesmo e-mail.
 * @param emailDailyCap    Envios por dia; códigos usam até aqui.
 * @param codesFallbackEmail Parte do teto que só os códigos usam.
 * @param siteUrl            Endereço público do site, para os links dos e-mails.
 * @param privacyEmail   Canal de contato dos titulares (LGPD), citado nos e-mails.
 */
public record AccountParameters(byte[] codesSecret, Duration codesInterval, int emailDailyCap, int codesFallbackEmail,
                              String siteUrl, String privacyEmail) {}
