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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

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

    /** UTC day of the last half-cap warning, so the log gets at most one per day. */
    private final AtomicReference<LocalDate> halfCapWarnedOn = new AtomicReference<>();

    /** Receives the email sender, the sending log and the account settings with the daily cap. */
    public AccountMail(EmailSendingPort sending, EmailLogPort registryEntry, AccountParameters parameters) {
        this.sending = sending;
        this.registryEntry = registryEntry;
        this.parameters = parameters;
    }

    /** Builds an email in the site's template: plain text and HTML with the visual identity. */
    public EmailSendingPort.Email email(String to, Message m) {
        return new EmailSendingPort.Email(
            to,
            m.subject(),
            m.text(),
            EmailTemplate.html(m, parameters.siteUrl())
        );
    }

    /**
     * Sends an email with a code to an existing account. It may use the whole daily cap.
     *
     * @throws ServiceBusyException (503) when the email does not fit under the cap or the sending fails
     */
    public void code(String kind, Long userId, String to, Message m) {
        sendCode(
            kind,
            userId,
            to,
            m,
            parameters.emailDailyCap()
        );
    }

    /**
     * Sends the code of a new registration. Like the notices, it may use the daily cap minus
     * the reserve kept for the codes of existing accounts.
     *
     * @throws ServiceBusyException (503) when the email does not fit under its part of the cap or the sending fails
     */
    public void registrationCode(String kind, String to, Message m) {
        sendCode(
            kind,
            null,
            to,
            m,
            parameters.emailDailyCap() - parameters.codesFallbackEmail()
        );
    }

    /**
     * Sends an email with a code while the emails sent today stay below the limit. The sending
     * log records whether it was sent, failed or did not fit under the limit.
     *
     * @param limit emails per UTC day this kind of code may reach
     * @throws ServiceBusyException (503) when the email does not fit under the limit or the sending fails
     */
    private void sendCode(String kind, Long userId, String to, Message m, int limit) {
        int sent = sentToday();
        if (sent >= limit) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.CAP_REACHED);
            throw unavailable();
        }

        try {
            sending.send(email(to, m));
            registryEntry.register(userId, kind, EmailLogPort.Situation.SENT);
            warnAtHalfCap(sent + 1);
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
        return warning(kind, userId, email(to, m));
    }

    /**
     * Sends a complete notice email. Notices
     * may use the daily cap minus the reserve kept for codes.
     *
     * @return false when the notice did not fit under the cap or the sending failed
     */
    public boolean warning(String kind, Long userId, EmailSendingPort.Email email) {
        int sent = sentToday();
        if (sent >= parameters.emailDailyCap() - parameters.codesFallbackEmail()) {
            registryEntry.register(userId, kind, EmailLogPort.Situation.CAP_REACHED);
            return false;
        }

        try {
            sending.send(email);
            registryEntry.register(userId, kind, EmailLogPort.Situation.SENT);
            warnAtHalfCap(sent + 1);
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

    /**
     * Warns in the log, once per UTC day, when the emails sent reach half of the daily cap: an
     * early sign of a wave of registrations, before the codes run out.
     *
     * @param sent emails sent today, counting the one just sent
     */
    private void warnAtHalfCap(int sent) {
        int cap = parameters.emailDailyCap();
        if (sent * 2 < cap) {
            return;
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate warned = halfCapWarnedOn.get();
        if (!today.equals(warned) && halfCapWarnedOn.compareAndSet(warned, today)) {
            log.warn(
                "Half of the daily e-mail cap used: sent={} cap={}",
                sent,
                cap
            );
        }
    }

    /** Counts the emails sent since midnight UTC, the day used by the free plans of email services. */
    private int sentToday() {
        OffsetDateTime midnight = (LocalDate.now(ZoneOffset.UTC)
            .atStartOfDay()
            .atOffset(ZoneOffset.UTC)
        );

        return registryEntry.sentSince(midnight);
    }

    /** Builds the 503 error of a code email that could not be sent, with a retry delay of 600 seconds. */
    private static ServiceBusyException unavailable() {
        return new ServiceBusyException(
            "Serviço temporariamente indisponível. Tente novamente mais tarde.",
            600
        );
    }
}
