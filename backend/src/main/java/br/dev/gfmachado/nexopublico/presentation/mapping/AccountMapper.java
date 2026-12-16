package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ExportAccountDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountSessions;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy;
import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** HTTP conversions of the account routes: application results to responses. */
public final class AccountMapper {

    /** Static helpers only; the class is not instantiated. */
    private AccountMapper() {}

    /** Account details with the optional profile and the privacy policy acceptance state. */
    public static AccountResponse.User user(User u) {
        var p = u.profile();
        /**
         * An account without a profile is sent with a null profile. The acceptance is pending when the accepted
         * version is not the current privacy policy.
         */
        return new AccountResponse.User(
            u.id(),
            u.email(),
            u.createdOn(),
            p == null
                ? null
                : new AccountResponse.Profile(
                    p.name(),
                    p.birth(),
                    p.stateCode(),
                    p.profile().code()
                ),
            !PrivacyPolicy.currentAcceptance(u.acceptanceVersion()),
            u.acceptanceVersion(),
            u.acceptedAt()
        );
    }

    /** Opened session: token, expiry and the account details. */
    public static AccountResponse.OpenSession session(AccountSessions.OpenSession s) {
        return new AccountResponse.OpenSession(
            s.token(),
            s.expiresAt(),
            user(s.user())
        );
    }

    /** Listed session, with the flag that marks the current session. */
    public static AccountResponse.ListedSession session(ListSessionsUsecase.Session s) {
        return new AccountResponse.ListedSession(
            s.id(),
            s.description(),
            s.createdAt(),
            s.expiresAt(),
            s.current()
        );
    }

    /** Followed items, each with its recent news, and the maximum allowed. */
    public static AccountResponse.Following following(ListFollowsUsecase.Following s) {
        return new AccountResponse.Following(
            s.items()
                .stream()
                .map(
                    i -> new AccountResponse.FollowedItem(
                        i.follow().kind().code(),
                        i.follow().target(),
                        i.follow().name(),
                        i.follow().sex(),
                        i.follow().createdOn(),
                        i.news()
                            .stream()
                            .map(
                                n -> new AccountResponse.News(
                                    n.date(),
                                    n.kind().code(),
                                    n.text(),
                                    n.title(),
                                    n.summary(),
                                    n.vote(),
                                    n.outcome() == null
                                        ? null
                                        : n.outcome().code(),
                                    n.body(),
                                    n.path()
                                )
                            )
                        .toList()
                    )
                )
                .toList(),
            s.max()
        );
    }

    /** API key: id, name, prefix, creation and last use. */
    public static AccountResponse.ApiKey key(ApiKey c) {
        return new AccountResponse.ApiKey(
            c.id(),
            c.name(),
            c.prefix(),
            c.createdAt(),
            c.lastUsed()
        );
    }

    /** Usage panel: each active key with its total and daily series (within the window); the account total is their sum. */
    public static AccountResponse.AccountUsage usage(java.util.List<ApiKey> keys,
                                             java.util.List<ApiKeyUsagePort.KeyDay> days, int window) {
        /** Daily usage grouped by key id, in the order of the supplied days. */
        java.util.Map<Long, java.util.List<AccountResponse.DailyUsage>> byKey = new java.util.HashMap<>();
        for (ApiKeyUsagePort.KeyDay d : days) {
            byKey.computeIfAbsent(
                d.keyId(),
                k -> new java.util.ArrayList<>()
            )
                .add(
                    new AccountResponse.DailyUsage(
                        d.day().toString(),
                        d.requestCount()
                    )
                );
        }
        /** One-element array so the lambda below can add each key's total to the account total. */
        long[] total = {0};

        /** A key without usage in the window gets an empty series and a zero total. */
        java.util.List<AccountResponse.KeyUsage> items = keys
            .stream()
            .map(
                c -> {
                    java.util.List<AccountResponse.DailyUsage> series = byKey.getOrDefault(
                        c.id(),
                        java.util.List.of()
                    );
                    long t = series
                        .stream()
                        .mapToLong(AccountResponse.DailyUsage::requestCount)
                        .sum();
                    total[0] += t;
                    return new AccountResponse.KeyUsage(
                        c.id(),
                        c.name(),
                        c.prefix(),
                        t,
                        series
                    );
                }
            )
            .toList();
        return new AccountResponse.AccountUsage(window, total[0], items);
    }

    /** Account data export: account details, sessions, follows, API keys and a note on what is not exported. */
    public static AccountResponse.Data data(ExportAccountDataUsecase.Data d, ListFollowsUsecase.Following alerts,
                                            java.util.List<ApiKey> keys) {
        /** The export is stamped with the current UTC time. */
        return new AccountResponse.Data(
            OffsetDateTime.now(ZoneOffset.UTC),
            user(d.user()),
            d.user().lastSignIn(),
            d.sessions()
                .stream()
                .map(AccountMapper::session)
                .toList(),
            following(alerts),
            keys
                .stream()
                .map(AccountMapper::key)
                .toList(),
            "Dados pessoais guardados pelo NexoPúblico para esta conta. A senha é guardada só como hash (Argon2id) e não "
                + "pode ser exportada; os tokens de sessão, só como SHA-256."
        );
    }
}
