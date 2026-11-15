package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.EmailTemplate;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.EmailSendingPort;
import br.dev.gfmachado.nexopublico.core.port.account.EmailLogPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Envio dos e-mails das contas com teto diário (docs/spec-contas-ia-infra.md, 2.4). Códigos usam até o teto;
 * os demais e-mails (avisos), até o teto menos a reserva dos códigos. Um código que não cabe ou cujo envio falha
 * vira 503 para quem o pediu; um aviso que não cabe é descartado e registrado. Nada do conteúdo é gravado.
 */
@Component
public class AccountMail {

    private static final Logger log = LoggerFactory.getLogger(AccountMail.class);

    private final EmailSendingPort sending;
    private final EmailLogPort registryEntry;
    private final AccountParameters parameters;

    public AccountMail(EmailSendingPort sending, EmailLogPort registryEntry, AccountParameters parameters) {
        this.sending = sending;
        this.registryEntry = registryEntry;
        this.parameters = parameters;
    }

    /** E-mail no modelo do site: texto simples e HTML com a identidade visual. */
    public EmailSendingPort.Email email(String to, Message m, String unsubscription) {
        return new EmailSendingPort.Email(to, m.subject(), m.text(), EmailTemplate.html(m, parameters.siteUrl()), unsubscription);
    }

    /** E-mail com código: 503 se não couber no teto ou se o envio falhar. */
    public void code(String kind, Long userId, String to, Message m) {
        if (sentToday() >= parameters.emailDailyCap()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.RECUSADO_TETO);
            throw unavailable();
        }
        try {
            sending.send(email(to, m, null));
            registryEntry.register(userId, kind, EmailLogPort.Situation.ENVIADO);
        } catch (RuntimeException e) {
            log.error("Falha ao enviar e-mail {}: {}", kind, e.toString());
            registryEntry.register(userId, kind, EmailLogPort.Situation.FALHOU);
            throw unavailable();
        }
    }

    /** E-mail de aviso (sem código): devolve false se não coube no teto ou falhou, sem interromper quem chamou. */
    public boolean warning(String kind, Long userId, String to, Message m) {
        return warning(kind, userId, email(to, m, null));
    }

    /** Aviso com o e-mail completo (alertas, com o endereço de descadastro). */
    public boolean warning(String kind, Long userId, EmailSendingPort.Email email) {
        if (sentToday() >= parameters.emailDailyCap() - parameters.codesFallbackEmail()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.RECUSADO_TETO);
            return false;
        }
        try {
            sending.send(email);
            registryEntry.register(userId, kind, EmailLogPort.Situation.ENVIADO);
            return true;
        } catch (RuntimeException e) {
            log.error("Falha ao enviar e-mail {}: {}", kind, e.toString());
            registryEntry.register(userId, kind, EmailLogPort.Situation.FALHOU);
            return false;
        }
    }

    /** Enviados desde a meia-noite UTC (o dia dos planos gratuitos dos serviços de e-mail). */
    private int sentToday() {
        return registryEntry.sentSince(LocalDate.now(ZoneOffset.UTC).atStartOfDay().atOffset(ZoneOffset.UTC));
    }

    private static ServiceBusyException unavailable() {
        return new ServiceBusyException("Serviço temporariamente indisponível. Tente novamente mais tarde.", 600);
    }
}
