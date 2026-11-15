package br.dev.gfmachado.nexopublico.core.model;

/**
 * Filter de lançamentos de um deputado.
 *
 * @param deputadoId    Id interno do deputado.
 * @param mes           Opcional.
 * @param expenseKindId Opcional.
 * @param pagina        A partir de 1.
 */
public record ExpenseCriteria(int deputadoId, int ano, Integer mes, Integer expenseKindId, int pagina, int size) {

    public long offset() {
        return (long) (pagina - 1) * size;
    }
}
