package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.application.service.ApiKeysService;
import br.dev.gfmachado.nexopublico.application.service.AccountsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.CreateApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.RevokeApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.service.ReportsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.OpenReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.DeleteReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.SaveReportUsecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.SetAlertFrequencyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnfollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnsubscribeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.FollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.UpdateProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.EndSessionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignInUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignOutUsecase;
import br.dev.gfmachado.nexopublico.core.rule.IpAddress;
import br.dev.gfmachado.nexopublico.presentation.api.InternalAccountApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.AccountMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/*
 * Implements the internal account routes called by the site's server.
 * The controller translates requests into use-case inputs and maps application
 * results to API responses. Spring registers it only when accounts are enabled.
 */
@RestController
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class InternalAccountController implements InternalAccountApi {

    /* Number of UTC calendar days covered by the API key usage page. */
    static final int USAGE_WINDOW_DAYS = 30;

    private final AccountsService accounts;
    private final AlertsService alerts;
    private final ReportsService reports;
    private final ApiKeysService keys;

    public InternalAccountController(AccountsService accounts, AlertsService alerts, ReportsService reports, ApiKeysService keys) {
        this.accounts = accounts;
        this.alerts = alerts;
        this.reports = reports;
        this.keys = keys;
    }

    /* Starts registration with the submitted details, the request IP key and the current date. */
    @Override
    public ResponseEntity<Void> registration(Registration c) {
        /* Only an explicit true value counts as acceptance. */
        accounts.startRegistration(
            new StartRegistrationUsecase.Input(
                c.email(),
                c.password(),
                c.name(),
                c.birth(),
                c.stateCode(),
                c.profile(),
                Boolean.TRUE.equals(c.acceptance()),
                ipKey(c.ip()),
                Dates.today()
            )
        );
        return ResponseEntity.accepted().build();
    }

    /* Confirms registration with the email and code and returns the opened session. */
    @Override
    public AccountResponse.OpenSession confirmRegistration(ConfirmRegistration c) {
        return AccountMapper.session(
            accounts.confirmRegistration(
                new ConfirmRegistrationUsecase.Input(
                    c.email(),
                    c.code(),
                    c.userAgent()
                )
            )
        );
    }

    /* Signs in with the supplied credentials and passes the IP key and user agent to the use case. */
    @Override
    public AccountResponse.OpenSession entry(SignIn e) {
        return AccountMapper.session(
            accounts.signIn(
                new SignInUsecase.Input(
                    e.email(),
                    e.password(),
                    ipKey(e.ip()),
                    e.userAgent()
                )
            )
        );
    }

    /* Resolves the supplied session and returns its account details. */
    @Override
    public AccountResponse.User session(Session s) {
        return AccountMapper.user(
            accounts.requireSession(s.session())
        );
    }

    /* Updates the signed-in account's profile using the current date and the same acceptance rule as registration. */
    @Override
    public ResponseEntity<Void> profile(Profile p) {
        long id = accounts.requireSession(p.session()).id();

        accounts.updateProfile(
            new UpdateProfileUsecase.Input(
                id,
                p.name(),
                p.birth(),
                p.stateCode(),
                p.profile(),
                Boolean.TRUE.equals(p.acceptance()),
                Dates.today()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Signs out the supplied session or all sessions, according to the request flag. */
    @Override
    public ResponseEntity<Void> signOut(SignOut s) {
        accounts.signOut(
            new SignOutUsecase.Input(
                s.session(),
                s.everyOne()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Lists sessions for the account and supplies the current session token to the use case. */
    @Override
    public List<AccountResponse.ListedSession> sessions(Session s) {
        long id = accounts.requireSession(s.session()).id();

        return accounts.sessions(
            new ListSessionsUsecase.Input(
                id,
                s.session()
            )
        )
            .stream()
            .map(AccountMapper::session)
            .toList();
    }

    /* Ends the requested session for the signed-in account. */
    @Override
    public ResponseEntity<Void> endSession(EndSession e) {
        long id = accounts.requireSession(e.session()).id();

        accounts.endSession(
            new EndSessionUsecase.Input(
                id,
                e.id()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Starts password recovery for the supplied email and passes the request IP key to the use case. */
    @Override
    public ResponseEntity<Void> recoverPassword(Recovery r) {
        accounts.startRecovery(
            new StartPasswordRecoveryUsecase.Input(
                r.email(),
                ipKey(r.ip())
            )
        );
        return ResponseEntity.accepted().build();
    }

    /* Completes password recovery using the email, confirmation code and new password. */
    @Override
    public ResponseEntity<Void> confirmRecovery(ConfirmRecovery c) {
        accounts.confirmRecovery(
            new ConfirmPasswordRecoveryUsecase.Input(
                c.email(),
                c.code(),
                c.newPasswordValue()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Starts an email change for the signed-in account using its current password. */
    @Override
    public ResponseEntity<Void> changeEmail(EmailChange t) {
        long id = accounts.requireSession(t.session()).id();

        accounts.startEmailChange(
            new StartEmailChangeUsecase.Input(
                id,
                t.password(),
                t.newEmail(),
                ipKey(t.ip())
            )
        );
        return ResponseEntity.accepted().build();
    }

    /* Confirms the pending email change using the current account ID and supplied code. */
    @Override
    public ResponseEntity<Void> confirmEmailChange(Code c) {
        long id = accounts.requireSession(c.session()).id();

        accounts.confirmEmailChange(
            new ConfirmEmailChangeUsecase.Input(
                id,
                c.code()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Starts account deletion using the current account ID, password and request IP key. */
    @Override
    public ResponseEntity<Void> remove(AccountDeletion e) {
        long id = accounts.requireSession(e.session()).id();
        accounts.startDeletion(
            new StartAccountDeletionUsecase.Input(
                id,
                e.password(),
                ipKey(e.ip())
            )
        );
        return ResponseEntity.accepted().build();
    }

    /* Confirms account deletion using the current account ID and supplied code. */
    @Override
    public ResponseEntity<Void> confirmDeletion(Code c) {
        long id = accounts.requireSession(c.session()).id();
        accounts.confirmDeletion(
            new ConfirmAccountDeletionUsecase.Input(
                id,
                c.code()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Returns the items followed by the signed-in account, each with its recent news. */
    @Override
    public AccountResponse.Following follows(Session s) {
        return AccountMapper.following(alerts.follows(accounts.requireSession(s.session()).id()));
    }

    /* Adds the item identified by its kind and target to the signed-in account's follows. */
    @Override
    public ResponseEntity<Void> follow(Item i) {
        long id = accounts.requireSession(i.session()).id();
        alerts.follow(
            new FollowUsecase.Input(
                id,
                i.kind(),
                i.target()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Removes the item identified by its kind and target from the signed-in account's follows. */
    @Override
    public ResponseEntity<Void> unfollow(Item i) {
        long id = accounts.requireSession(i.session()).id();
        alerts.unfollow(
            new UnfollowUsecase.Input(
                id,
                i.kind(),
                i.target()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /* Lists the API keys registered to the signed-in account. */
    @Override
    public ResponseEntity<Void> frequency(Frequency f) {
        long id = accounts.requireSession(f.session()).id();
        alerts.setFrequency(new SetAlertFrequencyUsecase.Input(id, f.frequency()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> unsubscription(Unsubscribe d) {
        alerts.unsubscribe(new UnsubscribeUsecase.Input(d.user(), d.token()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ReportSummary> reports(Session s) {
        return reports.list(accounts.requireSession(s.session()).id()).stream().map(AccountMapper::report).toList();
    }

    @Override
    public AccountResponse.ReportSummary saveReport(NewReport r) {
        long user = accounts.requireSession(r.session()).id();
        List<Report.DataSlice> slices = r.slices() == null ? List.of()
                : r.slices().stream().map(x -> new Report.DataSlice(x.source(), x.load())).toList();
        long id = reports.save(new SaveReportUsecase.Input(user, r.title(), r.input(), slices, r.model(), r.effort(),
                r.systemVersion(), r.text(), r.usage()));
        return AccountMapper.report(new Report.Summary(id, null, r.model(), null));
    }

    @Override
    public AccountResponse.SavedReport openReport(ReportId r) {
        long user = accounts.requireSession(r.session()).id();
        return AccountMapper.report(reports.open(new OpenReportUsecase.Input(user, r.id())));
    }

    @Override
    public ResponseEntity<Void> deleteReport(ReportId r) {
        long user = accounts.requireSession(r.session()).id();
        reports.remove(new DeleteReportUsecase.Input(user, r.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ApiKey> keys(Session s) {
        return keys.list(accounts.requireSession(s.session()).id()).stream().map(AccountMapper::key).toList();
    }

    @Override
    public AccountResponse.CreatedKey createKey(NewApiKey c) {
        var created = keys.create(new CreateApiKeyUsecase.Input(accounts.requireSession(c.session()).id(), c.name()));
        return new AccountResponse.CreatedKey(created.id(), created.key(), created.prefix());
    }

    @Override
    public ResponseEntity<Void> revokeKey(KeyId c) {
        keys.revoke(new RevokeApiKeyUsecase.Input(accounts.requireSession(c.session()).id(), c.id()));
        return ResponseEntity.noContent().build();
    }

    /** API key usage over a window of {@value #USAGE_WINDOW_DAYS} days (account usage page). */
    @Override
    public AccountResponse.AccountUsage usage(Session s) {
        long id = accounts.requireSession(s.session()).id();
        /* The inclusive window ends on the current UTC date. */
        java.time.LocalDate since = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
            .minusDays(USAGE_WINDOW_DAYS - 1L);
        return AccountMapper.usage(
            keys.list(id),
            keys.usage(id, since),
            USAGE_WINDOW_DAYS
        );
    }

    /* Exports account data, followed items and API keys. */
    @Override
    public AccountResponse.Data export(Session s) {
        long id = accounts.requireSession(s.session()).id();
        List<Report> saved = reports.list(id).stream()
                .map(r -> reports.open(new OpenReportUsecase.Input(id, r.id()))).toList();
        return AccountMapper.data(accounts.export(id), alerts.follows(id), saved, keys.list(id));
    }

    /*
     * Trims the supplied address and derives the key used by per-IP limits.
     * IPv6 addresses share a key within the same /64. A missing or blank
     * address yields null, which skips the per-IP limit.
     */
    private static String ipKey(String ip) {
        return ip == null || ip.isBlank()
            ? null
            : IpAddress.key(ip.strip());
    }
}