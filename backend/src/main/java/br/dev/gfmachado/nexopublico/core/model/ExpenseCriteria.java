package br.dev.gfmachado.nexopublico.core.model;

/**
 * Filter de lançamentos de um deputado.
 *
 * @param deputyId    Id interno do deputado.
 * @param month           Opcional.
 * @param expenseKindId Opcional.
 * @param page        A partir de 1.
 */
public record ExpenseCriteria(int deputyId, int year, Integer month, Integer expenseKindId, int page, int size) {

    public long offset() {
        return (long) (page - 1) * size;
    }
}
