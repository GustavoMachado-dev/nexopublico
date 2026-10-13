package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.CriterioDespesas;

/**
 * Entrada de BuscarGastosDeputadoUsecase, já com padrões aplicados.
 *
 * @param idCamara    Id do deputado na Câmara.
 * @param mes         Opcional.
 * @param categoriaId Opcional (id de core.tipo_despesa).
 */
public record GastosDeputadoFiltroDTO(int idCamara, int ano, Integer mes, Integer categoriaId, int pagina, int itens) {

    public CriterioDespesas toCriterio(int deputadoId) {
        return new CriterioDespesas(deputadoId, ano, mes, categoriaId, pagina, itens);
    }
}
