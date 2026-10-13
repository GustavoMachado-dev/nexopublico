package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaGastosPorta;
import org.springframework.stereotype.Component;

/** Panorama dos gastos da cota: totais, série mensal, categorias, maiores deputados e partidos. */
@Component
public class BuscarPanoramaGastosUsecase implements Usecase<GastosConsulta.Filtro, GastosConsulta.Panorama> {

    static final int LIMITE_RANKING = 20;

    private final ConsultaGastosPorta porta;

    public BuscarPanoramaGastosUsecase(ConsultaGastosPorta porta) {
        this.porta = porta;
    }

    @Override
    public GastosConsulta.Panorama executar(GastosConsulta.Filtro entrada) {
        return porta.panorama(entrada, LIMITE_RANKING);
    }
}
