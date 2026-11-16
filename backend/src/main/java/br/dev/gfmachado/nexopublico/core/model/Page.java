package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;
import java.util.function.Function;

/**
 * A page of results.
 *
 * @param items   Items on this page.
 * @param page  Page number, starting at 1.
 * @param size Requested items per page.
 * @param total   Total number of items across all pages.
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
