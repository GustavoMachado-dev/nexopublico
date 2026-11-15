package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;

/**
 * SignIn de FindDeputySpendingUsecase, já com padrões aplicados.
 *
 * @param chamberId    Id do deputado na Câmara.
 * @param month         Opcional.
 * @param categoryId Opcional (id de core.tipo_despesa).
 */
public record DeputySpendingFilterDTO(int chamberId, int year, Integer month, Integer categoryId, int page, int items) {

    public ExpenseCriteria toCriterion(int deputyId) {
        return new ExpenseCriteria(deputyId, year, month, categoryId, page, items);
    }
}
