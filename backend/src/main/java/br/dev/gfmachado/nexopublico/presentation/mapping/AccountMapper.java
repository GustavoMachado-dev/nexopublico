package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ExportAccountDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountSessions;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy;
import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class AccountMapper {

    private AccountMapper() {}

    public static AccountResponse.User user(User u) {
        var p = u.profile();
        return new AccountResponse.User(u.id(), u.email(), u.createdOn(),
                p == null ? null : new AccountResponse.Profile(p.name(), p.birth(), p.stateCode(), p.profile().name()),
                !PrivacyPolicy.currentAcceptance(u.acceptanceVersion()), u.acceptanceVersion(), u.acceptedAt());
    }

    public static AccountResponse.OpenSession session(AccountSessions.OpenSession s) {
        return new AccountResponse.OpenSession(s.token(), s.expiresAt(), user(s.user()));
    }

    public static AccountResponse.ListedSession session(ListSessionsUsecase.Session s) {
        return new AccountResponse.ListedSession(s.id(), s.description(), s.createdAt(), s.expiresAt(), s.current());
    }

    public static AccountResponse.Following following(ListFollowsUsecase.Following s) {
        return new AccountResponse.Following(s.frequency().name(),
                s.items().stream().map(i -> new AccountResponse.FollowedItem(i.kind().name(), i.target(), i.name(), i.createdOn())).toList(),
                s.max());
    }

    public static AccountResponse.ReportSummary report(Report.Summary r) {
        return new AccountResponse.ReportSummary(r.id(), r.title(), r.model(), r.createdOn());
    }

    public static AccountResponse.SavedReport report(Report r) {
        return new AccountResponse.SavedReport(r.id(), r.title(), r.input(),
                r.slices().stream().map(x -> new AccountResponse.DataSlice(x.source(), x.load())).toList(), r.model(), r.effort(),
                r.systemVersion(), r.text(), r.usage(), r.createdOn());
    }

    public static AccountResponse.ApiKey key(ApiKey c) {
        return new AccountResponse.ApiKey(c.id(), c.name(), c.prefix(), c.createdAt(), c.lastUsed());
    }

    /** Usage panel: each active key with its total and daily series (within the window); the account total is their sum. */
    public static AccountResponse.AccountUsage usage(java.util.List<ApiKey> keys,
                                             java.util.List<ApiKeyUsagePort.KeyDay> days, int window) {
        java.util.Map<Long, java.util.List<AccountResponse.DailyUsage>> byKey = new java.util.HashMap<>();
        for (ApiKeyUsagePort.KeyDay d : days) {
            byKey.computeIfAbsent(d.keyId(), k -> new java.util.ArrayList<>())
                    .add(new AccountResponse.DailyUsage(d.day().toString(), d.requestCount()));
        }
        long[] total = {0};
        java.util.List<AccountResponse.KeyUsage> items = keys.stream().map(c -> {
            java.util.List<AccountResponse.DailyUsage> series = byKey.getOrDefault(c.id(), java.util.List.of());
            long t = series.stream().mapToLong(AccountResponse.DailyUsage::requestCount).sum();
            total[0] += t;
            return new AccountResponse.KeyUsage(c.id(), c.name(), c.prefix(), t, series);
        }).toList();
        return new AccountResponse.AccountUsage(window, total[0], items);
    }

    public static AccountResponse.Data data(ExportAccountDataUsecase.Data d, ListFollowsUsecase.Following alerts,
                                            java.util.List<Report> reports, java.util.List<ApiKey> keys) {
        return new AccountResponse.Data(OffsetDateTime.now(ZoneOffset.UTC), user(d.user()), d.user().lastSignIn(),
                d.sessions().stream().map(AccountMapper::session).toList(), following(alerts),
                reports.stream().map(AccountMapper::report).toList(), keys.stream().map(AccountMapper::key).toList(),
                "Dados pessoais guardados pelo NexoPúblico para esta conta. A senha é guardada só como hash (Argon2id) e não "
                        + "pode ser exportada; os tokens de sessão, só como SHA-256.");
    }
}
