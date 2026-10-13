package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados.
 *
 * @param itens   Itens desta página.
 * @param pagina  Número da página, a partir de 1.
 * @param tamanho Itens por página pedidos.
 * @param total   Total de itens em todas as páginas.
 */
public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total) {

    public Pagina {
        itens = List.copyOf(itens);
    }

    public int totalPaginas() {
        return tamanho == 0 ? 0 : (int) ((total + tamanho - 1) / tamanho);
    }

    public <R> Pagina<R> map(Function<T, R> conversao) {
        return new Pagina<>(itens.stream().map(conversao).toList(), pagina, tamanho, total);
    }
}
