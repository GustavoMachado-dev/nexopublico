package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;

/**
 * Input of FindDeputySpendingUsecase, with defaults already applied.
 *
 * chamberId is the deputy's ID in the Chamber. month and categoryId are
 * optional and may be null; categoryId identifies a row of core.tipo_despesa.
 */
public record DeputySpendingFilterDTO(
    int chamberId,
    int year,
    Integer month,
    Integer categoryId,
    int page,
    int items
) {

    public ExpenseCriteria toCriterion(int deputyId) {
        return new ExpenseCriteria(deputyId, year, month, categoryId, page, items);
    }
}
