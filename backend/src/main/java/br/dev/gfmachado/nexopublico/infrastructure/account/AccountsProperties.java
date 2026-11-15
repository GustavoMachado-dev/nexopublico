package br.dev.gfmachado.nexopublico.infrastructure.account;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Contas de usuário (prefixo "nexopublico.contas"). Ver docs/spec-contas-ia-infra.md.
 *
 * @param enabled           Liga as rotas /interno/conta. Desligado, o site fica como antes das contas.
 * @param codesSecret       Segredo do HMAC dos códigos de verificação (32 bytes aleatórios, em base64 ou texto).
 *                             Obrigatório com as contas ligadas.
 * @param codesInterval     Intervalo mínimo entre dois códigos para o mesmo e-mail.
 * @param senderEmail       Remetente dos e-mails, ex.: "NexoPúblico <nao-responda@nexopub.gfmachado.dev.br>".
 * @param emailDailyCap      Envios por dia (UTC), abaixo do plano gratuito do serviço de e-mail. Códigos usam até o
 *                             teto; os demais e-mails (alertas, avisos), até o teto menos {@code emailReservaCodigos}.
 * @param codesFallbackEmail  Parte do teto reservada aos códigos.
 * @param checkLeakedPassword Consultar a Pwned Passwords no cadastro e na troca de senha.
 * @param siteUrl              Endereço público do site, para os links dos e-mails.
 * @param privacyEmail     Canal de contato dos titulares (LGPD), citado nos e-mails.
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
