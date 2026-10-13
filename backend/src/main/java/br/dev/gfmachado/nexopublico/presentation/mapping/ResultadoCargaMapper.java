package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.presentation.response.ResultadoCargaResponse;

public final class ResultadoCargaMapper {

    private ResultadoCargaMapper() {}

    public static ResultadoCargaResponse toResponse(ResultadoCargaDTO r) {
        return new ResultadoCargaResponse(r.cargaId(), r.recurso(), r.referencia(), r.situacao().name(),
                r.linhasLidas(), r.linhasGravadas(), r.linhasIgnoradas(), r.duracao().toMillis(), r.erro());
    }
}
