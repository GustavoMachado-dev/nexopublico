package br.dev.gfmachado.nexopublico.core.model;

import java.time.Duration;

/**
 * Pairâmetros das contas que vêm da configuração (ver infrastructure/conta/AccountsProperties).
 *
 * @param segredoCodigos     Segredo do HMAC dos códigos de verificação.
 * @param intervaloCodigos   Intervalo mínimo entre dois códigos para o mesmo e-mail.
 * @param emailTetoDiario    Envios por dia; códigos usam até aqui.
 * @param emailReservaCodigos Parte do teto que só os códigos usam.
 * @param siteUrl            Endereço público do site, para os links dos e-mails.
 * @param emailPrivacidade   Canal de contato dos titulares (LGPD), citado nos e-mails.
 */
public record AccountParameters(byte[] segredoCodigos, Duration intervaloCodigos, int emailTetoDiario, int emailReservaCodigos,
                              String siteUrl, String emailPrivacidade) {}
