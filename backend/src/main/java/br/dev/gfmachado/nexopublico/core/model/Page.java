package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados.
 *
 * @param items   Itens desta página.
 * @param page  Número da página, a partir de 1.
 * @param size Itens por página pedidos.
 * @param total   Total de itens em todas as páginas.
 */
public record Page<T>(List<T> items, int page, int size, long total) {

    public Page {
        items = List.copyOf(items);
    }

    public int totalPages() {
        return size == 0 ? 0 : (int) ((total + size - 1) / size);
    }

    public <R> Page<R> map(Function<T, R> conversion) {
        return new Page<>(items.stream().map(conversion).toList(), page, size, total);
    }
}
