package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.PublishedGroups;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Registered audience, by state (UF), age bracket and usage profile, only in groups of at least {@value #MIN}
 * accounts (PublishedGroups). Counts only accounts with a complete profile.
 *
 * Usage metrics: the same breakdown among the accounts that use each feature (AccountFeatureUsage), with the same
 * threshold. A feature with fewer than {@value #MIN} accounts does not publish even the total.
 */
@Component
public class QueryPublicUsageUsecase implements Usecase<LocalDate, QueryPublicUsageUsecase.PublicStats> {

    public static final int MIN = 5;

    /** @param total Null when there are fewer than {@value #MIN} accounts: nothing is published. */
    public record PublicStats(Long total, List<PublishedGroups.Group> byState, List<PublishedGroups.Group> byBin,
                          List<PublishedGroups.Group> byProfile, List<Usage> usage) {}

    /** @param accounts Null with fewer than {@value #MIN} accounts using the feature. */
    public record Usage(AccountFeatureUsage action, Long accounts, List<PublishedGroups.Group> byState, List<PublishedGroups.Group> byBin,
                      List<PublishedGroups.Group> byProfile) {}

    private final UserPort users;

    public QueryPublicUsageUsecase(UserPort users) {
        this.users = users;
    }

    @Override
    public PublicStats execute(LocalDate today) {
        Map<String, Long> stateCode = users.countBy("uf", today);
        long total = stateCode.values().stream().mapToLong(Long::longValue).sum();
        if (total < MIN) return new PublicStats(null, List.of(), List.of(), List.of(), List.of());
        List<Usage> usage = Arrays.stream(AccountFeatureUsage.values()).map(a -> usage(a, today)).toList();
        return new PublicStats(total, PublishedGroups.publish(stateCode, MIN),
                PublishedGroups.publish(users.countBy("faixa", today), MIN),
                PublishedGroups.publish(users.countBy("perfil", today), MIN), usage);
    }

    private Usage usage(AccountFeatureUsage action, LocalDate today) {
        Map<String, Long> stateCode = users.countBy("uf", today, action);
        long accounts = stateCode.values().stream().mapToLong(Long::longValue).sum();
        if (accounts < MIN) return new Usage(action, null, List.of(), List.of(), List.of());
        return new Usage(action, accounts, PublishedGroups.publish(stateCode, MIN),
                PublishedGroups.publish(users.countBy("faixa", today, action), MIN),
                PublishedGroups.publish(users.countBy("perfil", today, action), MIN));
    }
}
