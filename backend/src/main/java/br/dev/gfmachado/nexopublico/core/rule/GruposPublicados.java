package br.dev.gfmachado.nexopublico.core.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Publicação de contagens de contas por grupo sem expor grupos pequenos: grupos com menos de {@code minimo} contas
 * são somados em {@value #OUTROS}. Com menos de {@code minimo} contas no total, nada é publicado.
 */
public final class GruposPublicados {

    public static final String OUTROS = "OUTROS";

    public record Grupo(String chave, long contas) {}

    private GruposPublicados() {}

    /** Grupos publicáveis, na ordem da contagem, com {@value #OUTROS} no fim; vazio se o total for menor que o mínimo. */
    public static List<Grupo> publicar(Map<String, Long> contagem, int minimo) {
        long total = contagem.values().stream().mapToLong(Long::longValue).sum();
        if (total < minimo) return List.of();
        List<Grupo> grupos = new ArrayList<>();
        long outros = 0;
        for (var e : contagem.entrySet()) {
            if (e.getValue() >= minimo) grupos.add(new Grupo(e.getKey(), e.getValue()));
            else outros += e.getValue();
        }
        grupos.sort((a, b) -> Long.compare(b.contas(), a.contas()));
        if (outros > 0) grupos.add(new Grupo(OUTROS, outros));
        return grupos;
    }
}
