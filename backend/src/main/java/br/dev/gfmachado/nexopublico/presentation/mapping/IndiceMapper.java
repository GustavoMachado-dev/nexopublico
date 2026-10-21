package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListarIndiceUsecase;
import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndiceConsulta;
import br.dev.gfmachado.nexopublico.presentation.response.IndiceResponse;

import java.util.List;

public final class IndiceMapper {

    private IndiceMapper() {}

    public static IndiceResponse.Resumo resumo(List<IndiceConsulta.Tipo> tipos) {
        return new IndiceResponse.Resumo(ListarIndiceUsecase.ITENS,
                tipos.stream().map(t -> new IndiceResponse.Tipo(t.tipo(), t.total(), t.atualizadoEm())).toList());
    }

    public static IndiceResponse.Pagina pagina(TipoIndice tipo, int pagina, List<IndiceConsulta.Item> itens) {
        return new IndiceResponse.Pagina(tipo.caminho(), pagina,
                itens.stream().map(i -> new IndiceResponse.Item(i.id(), i.atualizadoEm())).toList());
    }
}
