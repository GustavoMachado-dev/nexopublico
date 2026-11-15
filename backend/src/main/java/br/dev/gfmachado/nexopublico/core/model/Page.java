package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados.
 *
 * @param itens   Itens desta página.
 * @param pagina  Número da página, a partir de 1.
 * @param size Itens por página pedidos.
 * @param total   Total de itens em todas as páginas.
 */
public record Page<T>(List<T> itens, int pagina, int size, long total) {

    public Page {
        itens = List.copyOf(itens);
    }

    public int totalPaginas() {
        return size == 0 ? 0 : (int) ((total + size - 1) / size);
    }

    public <R> Page<R> map(Function<T, R> conversion) {
        return new Page<>(itens.stream().map(conversion).toList(), pagina, size, total);
    }
}
