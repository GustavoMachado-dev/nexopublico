package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.OrigensEAcessos;
import br.dev.gfmachado.nexopublico.core.port.AcessoArquivoPorta;
import br.dev.gfmachado.nexopublico.core.port.VisitaPorta;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Origem das visitas e acessos a arquivos nos últimos {@value #DIAS} dias, incluindo hoje. Uma origem com
 * menos de {@value #MINIMO_POR_ORIGEM} visitas no período não é publicada pelo nome (vai para "outras"): evita
 * expor domínios internos ou de baixa circulação, como a intranet de uma empresa.
 */
@Component
public class ConsultarOrigensUsecase implements Usecase<LocalDate, OrigensEAcessos> {

    static final int DIAS = 30;
    static final int MINIMO_POR_ORIGEM = 5;

    private final VisitaPorta visitas;
    private final AcessoArquivoPorta acessos;

    public ConsultarOrigensUsecase(VisitaPorta visitas, AcessoArquivoPorta acessos) {
        this.visitas = visitas;
        this.acessos = acessos;
    }

    @Override
    public OrigensEAcessos executar(LocalDate hoje) {
        LocalDate inicio = hoje.minusDays(DIAS - 1);
        return new OrigensEAcessos(inicio, hoje, MINIMO_POR_ORIGEM, visitas.origens(inicio, hoje, MINIMO_POR_ORIGEM),
                acessos.acessos(inicio, hoje));
    }
}
