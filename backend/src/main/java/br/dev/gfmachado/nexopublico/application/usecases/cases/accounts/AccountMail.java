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
 * Sending of account e-mails with a daily cap (docs/spec-contas-ia-infra.md, 2.4). Codes may use up to the cap;
 * the other e-mails (notices), up to the cap minus the reserve for codes. A code that does not fit or whose sending
 * fails becomes 503 for the requester; a notice that does not fit is discarded and logged. No content is stored.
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

    /** E-mail in the site's template: plain text and HTML with the visual identity. */
    public EmailSendingPort.Email email(String to, Message m, String unsubscription) {
        return new EmailSendingPort.Email(to, m.subject(), m.text(), EmailTemplate.html(m, parameters.siteUrl()), unsubscription);
    }

    /** E-mail with a code: 503 if it does not fit under the cap or if sending fails. */
    public void code(String kind, Long userId, String to, Message m) {
        if (sentToday() >= parameters.emailDailyCap()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.RECUSADO_TETO);
            throw unavailable();
        }
        try {
            sending.send(email(to, m, null));
            registryEntry.register(userId, kind, EmailLogPort.Situation.ENVIADO);
        } catch (RuntimeException e) {
            log.error("Failed to send e-mail {}: {}", kind, e.toString());
            registryEntry.register(userId, kind, EmailLogPort.Situation.FALHOU);
            throw unavailable();
        }
    }

    /** Notice e-mail (no code): false if it did not fit under the cap or failed, without interrupting the caller. */
    public boolean warning(String kind, Long userId, String to, Message m) {
        return warning(kind, userId, email(to, m, null));
    }

    /** Notice with the complete e-mail (alerts, with the unsubscribe address). */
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
            log.error("Failed to send e-mail {}: {}", kind, e.toString());
            registryEntry.register(userId, kind, EmailLogPort.Situation.FALHOU);
            return false;
        }
    }

    /** Sent since midnight UTC (the day used by the free plans of e-mail services). */
    private int sentToday() {
        return registryEntry.sentSince(LocalDate.now(ZoneOffset.UTC).atStartOfDay().atOffset(ZoneOffset.UTC));
    }

    private static ServiceBusyException unavailable() {
        return new ServiceBusyException("Serviço temporariamente indisponível. Tente novamente mais tarde.", 600);
    }
}
