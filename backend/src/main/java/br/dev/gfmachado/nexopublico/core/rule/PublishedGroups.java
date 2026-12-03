package br.dev.gfmachado.nexopublico.core.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Publishing account counts per group without exposing small groups: groups with fewer than {@code min} accounts
 * are summed into {@value #OTHERS}. With fewer than {@code min} accounts in total, nothing is published.
 */
public final class PublishedGroups {

    public static final String OTHERS = "OUTROS";

    public record Group(String key, long accounts) {}

    private PublishedGroups() {}

    /** Publishable groups, in count order, with {@value #OTHERS} last; empty if the total is below the minimum. */
    public static List<Group> publish(Map<String, Long> counted, int min) {
        /** Total accounts: below the minimum, nothing is published. */
        long total = counted.values().stream()
            .mapToLong(Long::longValue)
        .sum();

        if (total < min) return List.of();

        /** Groups with at least {@code min} accounts are published; the smaller ones are summed into OTHERS. */
        List<Group> groups = new ArrayList<>();
        long others = 0;
        for (var e : counted.entrySet()) {
            if (e.getValue() >= min) groups.add(new Group(e.getKey(), e.getValue()));
            else others += e.getValue();
        }

        /** Largest first, OTHERS last. */
        groups.sort((a, b) -> Long.compare(b.accounts(), a.accounts()));
        if (others > 0) groups.add(new Group(OTHERS, others));

        return groups;
    }
}
