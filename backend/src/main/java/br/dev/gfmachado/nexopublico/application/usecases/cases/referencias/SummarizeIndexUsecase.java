package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.IndexQueryPort;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Total e data de atualização de cada tipo do índice: o sitemap divide cada tipo em páginas a partir daqui. */
@Component
public class SummarizeIndexUsecase implements Usecase<Void, List<IndexQueries.Kind>> {

    private final IndexQueryPort porta;

    public SummarizeIndexUsecase(IndexQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public List<IndexQueries.Kind> executar(Void entrada) {
        return Arrays.stream(IndexKind.values()).map(porta::tipo).toList();
    }
}
