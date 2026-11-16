package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.port.account.EmailLogPort;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;

/**
 * Retention (docs/spec-contas-ia-infra.md, 2.6, decision D-7): registrations and codes expired more than 24 h ago,
 * sessions expired more than 7 days ago, password attempts older than 1 day, e-mail sending records older
 * than 90 days; notice to accounts with no sign-in for
 * {@link #INACTIVITY} and deletion of those notified {@link #DEADLINE_AFTER_NOTICE} ago that did not sign in after
 * the notice.
 */
@Component
public class CleanUpAccountsUsecase implements Usecase<Void, CleanUpAccountsUsecase.Summary> {

    static final Period INACTIVITY = Period.ofMonths(12);
    static final Duration DEADLINE_AFTER_NOTICE = Duration.ofDays(30);

    public record Summary(int registrations, int codes, int sessions, int attempts, int sendings, int notified, int deleted) {}

    private final PendingRegistrationPort pendingCount;
    private final CodePort codes;
    private final SessionPort sessions;
    private final PasswordAttemptPort attempts;
    private final UserPort users;
    private final EmailLogPort sendings;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public CleanUpAccountsUsecase(PendingRegistrationPort pendingCount, CodePort codes, SessionPort sessions,
                               PasswordAttemptPort attempts, UserPort users, EmailLogPort sendings,
                               AccountMail mail, AccountParameters parameters) {
        this.sendings = sendings;
        this.pendingCount = pendingCount;
        this.codes = codes;
        this.sessions = sessions;
        this.attempts = attempts;
        this.users = users;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Summary execute(Void entry) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        int registrations = pendingCount.deleteExpiredCodes(now.minusHours(24));
        int deletedCodes = codes.deleteExpiredCodes(now.minusHours(24));
        int sess = sessions.deleteExpired(now.minusDays(7));
        int att = attempts.deleteBefore(now.minusDays(1));
        int env = sendings.deleteBefore(now.minusDays(90));
        int notified = 0;
        for (User u : users.unnotifiedAndInactiveSince(now.minus(INACTIVITY))) {
            var m = AccountMessages.inactivityNotice(parameters.siteUrl());
            // Only marks the notice if the e-mail went out: without a notice, the account is not deleted.
            if (mail.warning("AVISO_INATIVIDADE", u.id(), u.email(), m)) {
                users.markInactivityNotice(u.id());
                notified++;
            }
        }
        int deleted = users.deleteInactiveNotifiedBefore(now.minus(DEADLINE_AFTER_NOTICE));
        return new Summary(registrations, deletedCodes, sess, att, env, notified, deleted);
    }
}
