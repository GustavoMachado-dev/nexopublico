package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;

/**
 * Input of FindDeputySpendingUsecase, with defaults already applied.
 *
 * @param chamberId  Deputy id in the Chamber.
 * @param month      Optional.
 * @param categoryId Optional (id from {@code core.tipo_despesa}).
 */
public record DeputySpendingFilterDTO(int chamberId, int year, Integer month, Integer categoryId, int page, int items) {

    public ExpenseCriteria toCriterion(int deputyId) {
        return new ExpenseCriteria(deputyId, year, month, categoryId, page, items);
    }
}
