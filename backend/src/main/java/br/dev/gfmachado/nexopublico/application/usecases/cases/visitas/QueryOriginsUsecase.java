package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Origin das visitas e acessos a arquivos nos últimos {@value #DIAS} dias, incluindo hoje. Uma origem com
 * menos de {@value #MINIMO_POR_ORIGEM} visitas no período não é publicada pelo nome (vai para "outras"): evita
 * expor domínios internos ou de baixa circulação, como a intranet de uma empresa.
 */
@Component
public class QueryOriginsUsecase implements Usecase<LocalDate, OriginsAndAccesses> {

    static final int DIAS = 30;
    static final int MINIMO_POR_ORIGEM = 5;

    private final VisitPort visitas;
    private final FileAccessPort acessos;

    public QueryOriginsUsecase(VisitPort visitas, FileAccessPort acessos) {
        this.visitas = visitas;
        this.acessos = acessos;
    }

    @Override
    public OriginsAndAccesses executar(LocalDate hoje) {
        LocalDate inicio = hoje.minusDays(DIAS - 1);
        return new OriginsAndAccesses(inicio, hoje, MINIMO_POR_ORIGEM, visitas.origens(inicio, hoje, MINIMO_POR_ORIGEM),
                acessos.acessos(inicio, hoje));
    }
}
