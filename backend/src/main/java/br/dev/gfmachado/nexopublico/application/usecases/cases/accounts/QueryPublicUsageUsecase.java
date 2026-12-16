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
 * Publishes audience and feature usage statistics for accounts with a complete
 * profile. Totals and groups by state, age bracket and usage profile use the
 * same minimum account count.
 */
@Component
public class QueryPublicUsageUsecase implements Usecase<LocalDate, QueryPublicUsageUsecase.PublicStats> {

    /** Minimum account count required for publication. */
    public static final int MIN = 5;

    /**
     * Holds the overall audience breakdown.
     * When the total is below MIN, the total is null and all lists are empty.
     */
    public record PublicStats(
        Long total,
        List<PublishedGroups.Group> byState,
        List<PublishedGroups.Group> byBin,
        List<PublishedGroups.Group> byProfile,
        List<Usage> usage
    ) {}

    /**
     * Holds the breakdown for one feature.
     * When fewer than MIN accounts use it, the count is null and all groups are empty.
     */
    public record Usage(
        AccountFeatureUsage action,
        Long accounts,
        List<PublishedGroups.Group> byState,
        List<PublishedGroups.Group> byBin,
        List<PublishedGroups.Group> byProfile
    ) {}

    private final UserPort users;

    /** Uses the account port to retrieve counts by dimension. */
    public QueryPublicUsageUsecase(UserPort users) {
        this.users = users;
    }

    /** Checks the audience total before querying feature usage and the other breakdowns. */
    @Override
    public PublicStats execute(LocalDate today) {
        Map<String, Long> stateCode = users.countBy("uf", today);
        long total = sumCounts(stateCode);

        if (total < MIN) {
            return new PublicStats(
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of()
            );
        }

        List<Usage> usage = Arrays.stream(AccountFeatureUsage.values())
            .map(a -> usage(a, today))
            .toList();

        return new PublicStats(
            total,
            PublishedGroups.publish(stateCode, MIN),
            PublishedGroups.publish(
                users.countBy("faixa", today),
                MIN
            ),
            PublishedGroups.publish(
                users.countBy("perfil", today),
                MIN
            ),
            usage
        );
    }

    /** Checks the feature total before querying the age and profile breakdowns. */
    private Usage usage(AccountFeatureUsage action, LocalDate today) {
        Map<String, Long> stateCode = users.countBy("uf", today, action);
        long accounts = sumCounts(stateCode);

        if (accounts < MIN) {
            return new Usage(
                action,
                null,
                List.of(),
                List.of(),
                List.of()
            );
        }

        return new Usage(
            action,
            accounts,
            PublishedGroups.publish(stateCode, MIN),
            PublishedGroups.publish(
                users.countBy("faixa", today, action),
                MIN
            ),
            PublishedGroups.publish(
                users.countBy("perfil", today, action),
                MIN
            )
        );
    }

    /** Sums the raw counts before applying the publication threshold. */
    private static long sumCounts(Map<String, Long> counts) {
        return counts.values()
            .stream()
            .mapToLong(Long::longValue)
            .sum();
    }
}
