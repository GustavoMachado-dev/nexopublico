package br.dev.gfmachado.nexopublico.core.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Publicação de contagens de contas por grupo sem expor grupos pequenos: grupos com menos de {@code minimo} contas
 * são somados em {@value #OUTROS}. Com menos de {@code minimo} contas no total, nada é publicado.
 */
public final class PublishedGroups {

    public static final String OTHERS = "OUTROS";

    public record Group(String key, long accounts) {}

    private PublishedGroups() {}

    /** Grupos publicáveis, na ordem da contagem, com {@value #OUTROS} no fim; vazio se o total for menor que o mínimo. */
    public static List<Group> publish(Map<String, Long> counted, int min) {
        long total = counted.values().stream().mapToLong(Long::longValue).sum();
        if (total < min) return List.of();
        List<Group> groups = new ArrayList<>();
        long others = 0;
        for (var e : counted.entrySet()) {
            if (e.getValue() >= min) groups.add(new Group(e.getKey(), e.getValue()));
            else others += e.getValue();
        }
        groups.sort((a, b) -> Long.compare(b.accounts(), a.accounts()));
        if (others > 0) groups.add(new Group(OTHERS, others));
        return groups;
    }
}
