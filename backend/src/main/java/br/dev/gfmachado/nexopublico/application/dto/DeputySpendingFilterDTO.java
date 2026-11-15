package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;

/**
 * SignIn de FindDeputySpendingUsecase, já com padrões aplicados.
 *
 * @param idCamara    Id do deputado na Câmara.
 * @param mes         Opcional.
 * @param categoriaId Opcional (id de core.tipo_despesa).
 */
public record DeputySpendingFilterDTO(int idCamara, int ano, Integer mes, Integer categoriaId, int pagina, int itens) {

    public ExpenseCriteria toCriterion(int deputadoId) {
        return new ExpenseCriteria(deputadoId, ano, mes, categoriaId, pagina, itens);
    }
}
