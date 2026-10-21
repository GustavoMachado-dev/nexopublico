package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndiceConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaIndicePorta;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Total e data de atualização de cada tipo do índice: o sitemap divide cada tipo em páginas a partir daqui. */
@Component
public class ResumirIndiceUsecase implements Usecase<Void, List<IndiceConsulta.Tipo>> {

    private final ConsultaIndicePorta porta;

    public ResumirIndiceUsecase(ConsultaIndicePorta porta) {
        this.porta = porta;
    }

    @Override
    public List<IndiceConsulta.Tipo> executar(Void entrada) {
        return Arrays.stream(TipoIndice.values()).map(porta::tipo).toList();
    }
}
