package br.dev.gfmachado.nexopublico.core.model;

/**
 * Filter for a deputy's expense entries.
 *
 * @param deputyId    Internal id of the deputy.
 * @param month           Optional.
 * @param expenseKindId Optional.
 * @param page        Starting at 1.
 */
public record ExpenseCriteria(int deputyId, int year, Integer month, Integer expenseKindId, int page, int size) {

    public long offset() {
        return (long) (page - 1) * size;
    }
}
