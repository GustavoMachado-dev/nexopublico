package br.dev.gfmachado.nexopublico.infrastructure.account;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Contas de usuário (prefixo "nexopublico.contas"). Ver docs/spec-contas-ia-infra.md.
 *
 * @param habilitado           Liga as rotas /interno/conta. Desligado, o site fica como antes das contas.
 * @param segredoCodigos       Segredo do HMAC dos códigos de verificação (32 bytes aleatórios, em base64 ou texto).
 *                             Obrigatório com as contas ligadas.
 * @param intervaloCodigos     Intervalo mínimo entre dois códigos para o mesmo e-mail.
 * @param emailRemetente       Remetente dos e-mails, ex.: "NexoPúblico <nao-responda@nexopub.gfmachado.dev.br>".
 * @param emailTetoDiario      Envios por dia (UTC), abaixo do plano gratuito do serviço de e-mail. Códigos usam até o
 *                             teto; os demais e-mails (alertas, avisos), até o teto menos {@code emailReservaCodigos}.
 * @param emailReservaCodigos  Parte do teto reservada aos códigos.
 * @param verificarSenhaVazada Consultar a Pwned Passwords no cadastro e na troca de senha.
 * @param siteUrl              Endereço público do site, para os links dos e-mails.
 * @param emailPrivacidade     Canal de contato dos titulares (LGPD), citado nos e-mails.
 */
@ConfigurationProperties("nexopublico.contas")
public record AccountsProperties(
        @DefaultValue("false") boolean habilitado,
        String segredoCodigos,
        @DefaultValue("60s") java.time.Duration intervaloCodigos,
        @DefaultValue("NexoPúblico <nao-responda@localhost>") String emailRemetente,
        @DefaultValue("250") int emailTetoDiario,
        @DefaultValue("50") int emailReservaCodigos,
        @DefaultValue("true") boolean verificarSenhaVazada,
        @DefaultValue("http://localhost:3000") String siteUrl,
        @DefaultValue("privacidade@gfmachado.dev.br") String emailPrivacidade
) {}
