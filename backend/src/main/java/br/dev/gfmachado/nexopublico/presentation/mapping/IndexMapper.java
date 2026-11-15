package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListIndexUsecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndexQueries;
import br.dev.gfmachado.nexopublico.presentation.response.IndexResponse;

import java.util.List;

public final class IndexMapper {

    private IndexMapper() {}

    public static IndexResponse.Summary resumo(List<IndexQueries.Kind> tipos) {
        return new IndexResponse.Summary(ListIndexUsecase.ITENS,
                tipos.stream().map(t -> new IndexResponse.Kind(t.tipo(), t.total(), t.atualizadoEm())).toList());
    }

    public static IndexResponse.Page pagina(IndexKind tipo, int pagina, List<IndexQueries.Item> itens) {
        return new IndexResponse.Page(tipo.caminho(), pagina,
                itens.stream().map(i -> new IndexResponse.Item(i.id(), i.atualizadoEm())).toList());
    }
}
