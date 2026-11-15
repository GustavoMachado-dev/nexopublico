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
 * Retenção (docs/spec-contas-ia-infra.md, 2.6, decisão D-7): cadastros e códigos expirados há mais de 24 h,
 * sessões expiradas há mais de 7 dias, tentativas de senha com mais de 1 dia, registros de envio de e-mail com
 * mais de 90 dias; aviso às contas sem entrada há
 * {@link #INACTIVITY} e exclusão das avisadas há {@link #DEADLINE_AFTER_NOTICE} que não entraram depois do aviso.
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
            // Só marca o aviso se o e-mail saiu: sem aviso, a conta não é excluída.
            if (mail.warning("AVISO_INATIVIDADE", u.id(), u.email(), m)) {
                users.markInactivityNotice(u.id());
                notified++;
            }
        }
        int deleted = users.deleteInactiveNotifiedBefore(now.minus(DEADLINE_AFTER_NOTICE));
        return new Summary(registrations, deletedCodes, sess, att, env, notified, deleted);
    }
}
