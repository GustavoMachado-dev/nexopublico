package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Histórico de partido, UF e situação do deputado em todas as legislaturas. */
@Component
public class BuscarTrajetoriaDeputadoUsecase implements Usecase<Integer, List<DeputadosConsulta.Mandato>> {

    private final ConsultaDeputadosPorta porta;

    public BuscarTrajetoriaDeputadoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public List<DeputadosConsulta.Mandato> executar(Integer entrada) {
        return porta.trajetoria(entrada);
    }
}
