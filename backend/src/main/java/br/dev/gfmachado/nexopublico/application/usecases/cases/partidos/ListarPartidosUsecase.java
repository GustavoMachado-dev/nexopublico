package br.dev.gfmachado.nexopublico.application.usecases.cases.partidos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaPartidosPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Partidos da legislatura com bancada, coesão, alinhamento com o governo e gastos. */
@Component
public class ListarPartidosUsecase implements Usecase<Integer, List<PartidosConsulta.Listagem>> {

    private final ConsultaPartidosPorta porta;

    public ListarPartidosUsecase(ConsultaPartidosPorta porta) {
        this.porta = porta;
    }

    @Override
    public List<PartidosConsulta.Listagem> executar(Integer entrada) {
        return porta.listar(entrada);
    }
}
