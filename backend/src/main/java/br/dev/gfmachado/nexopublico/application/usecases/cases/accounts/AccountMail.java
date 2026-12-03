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
 * Sends account emails under a daily cap (docs/spec-contas-ia-infra.md, 2.4).
 * Codes for existing accounts (recovery, email change, deletion) may use the whole cap;
 * registration codes and notices, the cap minus the reserve. Anyone can start a registration
 * for any address, so a wave of registrations cannot use up the codes of whoever lost the
 * password. A code email that does not fit or fails becomes a 503 for the requester; a notice
 * that does not fit is dropped and logged. The log warns once a day when half of the cap is
 * used. No email content is stored.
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

    /**
     * Sends an email with a code to an existing account. It may use the whole daily cap.
     *
     * @throws ServiceBusyException (503) when the email does not fit under the cap or the sending fails
     */
    public void code(String kind, Long userId, String to, Message m) {
        if (sentToday() >= parameters.emailDailyCap()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.CAP_REACHED);
            throw unavailable();
        }

        try {
            sending.send(email(to, m, null));
            registryEntry.register(userId, kind, EmailLogPort.Situation.SENT);
        } catch (RuntimeException e) {
            log.error(
                "Failed to send e-mail {}: {}",
                kind,
                e.toString()
            );
            registryEntry.register(userId, kind, EmailLogPort.Situation.FAILED);
            throw unavailable();
        }
    }

    /**
     * Sends a notice without a code in the site's template, without interrupting the caller.
     *
     * @return false when the notice did not fit under the cap or the sending failed
     */
    public boolean warning(String kind, Long userId, String to, Message m) {
        return warning(kind, userId, email(to, m, null));
    }

    /**
     * Sends a complete notice email. Notices
     * may use the daily cap minus the reserve kept for codes.
     *
     * @return false when the notice did not fit under the cap or the sending failed
     */
    public boolean warning(String kind, Long userId, EmailSendingPort.Email email) {
        if (sentToday() >= parameters.emailDailyCap() - parameters.codesFallbackEmail()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.CAP_REACHED);
            return false;
        }

        try {
            sending.send(email);
            registryEntry.register(userId, kind, EmailLogPort.Situation.SENT);
            return true;
        } catch (RuntimeException e) {
            log.error(
                "Failed to send e-mail {}: {}",
                kind,
                e.toString()
            );
            registryEntry.register(userId, kind, EmailLogPort.Situation.FAILED);
            return false;
        }
    }

    /** Sent since midnight UTC (the day used by the free plans of e-mail services). */
    private int sentToday() {
        return registryEntry.sentSince(LocalDate.now(ZoneOffset.UTC).atStartOfDay().atOffset(ZoneOffset.UTC));
    }

    private static ServiceBusyException unavailable() {
        return new ServiceBusyException(
            "Serviço temporariamente indisponível. Tente novamente mais tarde.",
            600
        );
    }
}
