package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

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

    static final int DAYS = 30;
    static final int MIN_PER_ORIGIN = 5;

    private final VisitPort visitas;
    private final FileAccessPort accesses;

    public QueryOriginsUsecase(VisitPort visitas, FileAccessPort accesses) {
        this.visitas = visitas;
        this.accesses = accesses;
    }

    @Override
    public OriginsAndAccesses execute(LocalDate hoje) {
        LocalDate inicio = hoje.minusDays(DAYS - 1);
        return new OriginsAndAccesses(inicio, hoje, MIN_PER_ORIGIN, visitas.origens(inicio, hoje, MIN_PER_ORIGIN),
                accesses.accesses(inicio, hoje));
    }
}
