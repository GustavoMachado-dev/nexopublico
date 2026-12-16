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
 * Applies the account retention rules in section 2.6 of
 * docs/spec-contas-ia-infra.md (decision D-7).
 * Deletion after an inactivity notice requires the notice deadline to pass
 * without a subsequent sign-in.
 */
@Component
public class CleanUpAccountsUsecase implements Usecase<Void, CleanUpAccountsUsecase.Summary> {

    /** Period without a sign-in before an account becomes eligible for a notice. */
    static final Period INACTIVITY = Period.ofMonths(12);

    /** Grace period following an inactivity notice. */
    static final Duration DEADLINE_AFTER_NOTICE = Duration.ofDays(30);

    /** Counts records removed and accounts notified during the cleanup. */
    public record Summary(
        int registrations,
        int codes,
        int sessions,
        int attempts,
        int sendings,
        int notified,
        int deleted
    ) {}

    private final PendingRegistrationPort pendingCount;
    private final CodePort codes;
    private final SessionPort sessions;
    private final PasswordAttemptPort attempts;
    private final UserPort users;
    private final EmailLogPort sendings;
    private final AccountMail mail;
    private final AccountParameters parameters;

    /** Receives the account ports, notification sender and account settings. */
    public CleanUpAccountsUsecase(
        PendingRegistrationPort pendingCount,
        CodePort codes,
        SessionPort sessions,
        PasswordAttemptPort attempts,
        UserPort users,
        EmailLogPort sendings,
        AccountMail mail,
        AccountParameters parameters
    ) {
        this.sendings = sendings;
        this.pendingCount = pendingCount;
        this.codes = codes;
        this.sessions = sessions;
        this.attempts = attempts;
        this.users = users;
        this.mail = mail;
        this.parameters = parameters;
    }

    /** Uses one UTC timestamp for retention, inactivity notices and account deletion. */
    @Override
    public Summary execute(Void entry) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime expiredCodeCutoff = now.minusHours(24);

        int registrations = pendingCount.deleteExpiredCodes(expiredCodeCutoff);
        int deletedCodes = codes.deleteExpiredCodes(expiredCodeCutoff);
        int sess = sessions.deleteExpired(now.minusDays(7));
        int att = attempts.deleteBefore(now.minusDays(1));
        int env = sendings.deleteBefore(now.minusDays(90));

        int notified = notifyInactiveAccounts(now.minus(INACTIVITY));
        int deleted = users.deleteInactiveNotifiedBefore(now.minus(DEADLINE_AFTER_NOTICE));

        return new Summary(
            registrations,
            deletedCodes,
            sess,
            att,
            env,
            notified,
            deleted
        );
    }

    /**
     * Notifies inactive accounts that have yet to receive a notice.
     * Records the notice only after the sender reports success.
     */
    private int notifyInactiveAccounts(OffsetDateTime inactiveSince) {
        int notified = 0;
        for (User u : users.unnotifiedAndInactiveSince(inactiveSince)) {
            var m = AccountMessages.inactivityNotice(parameters.siteUrl());
            if (mail.warning(
                "AVISO_INATIVIDADE",
                u.id(),
                u.email(),
                m
            )) {
                users.markInactivityNotice(u.id());
                notified++;
            }
        }
        return notified;
    }
}
