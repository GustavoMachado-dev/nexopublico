package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaGastosPorta;
import org.springframework.stereotype.Component;

/** Fornecedores que mais receberam no ano. */
@Component
public class ListarFornecedoresUsecase implements Usecase<GastosConsulta.FiltroFornecedores, Pagina<GastosConsulta.Fornecedor>> {

    private final ConsultaGastosPorta porta;

    public ListarFornecedoresUsecase(ConsultaGastosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<GastosConsulta.Fornecedor> executar(GastosConsulta.FiltroFornecedores entrada) {
        return porta.fornecedores(entrada);
    }
}
