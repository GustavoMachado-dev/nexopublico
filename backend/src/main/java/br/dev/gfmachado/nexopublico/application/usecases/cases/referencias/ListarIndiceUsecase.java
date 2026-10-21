package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndiceConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaIndicePorta;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Uma página do índice de um tipo, com {@value #ITENS} itens: o sitemap precisa de todos os ids, e as listagens
 * públicas paginam em 50. Por isso o índice só é exposto em /interno, para o servidor do site.
 */
@Component
public class ListarIndiceUsecase implements Usecase<ListarIndiceUsecase.Pedido, List<IndiceConsulta.Item>> {

    public static final int ITENS = 10_000;

    public record Pedido(TipoIndice tipo, int pagina) {}

    private final ConsultaIndicePorta porta;

    public ListarIndiceUsecase(ConsultaIndicePorta porta) {
        this.porta = porta;
    }

    @Override
    public List<IndiceConsulta.Item> executar(Pedido pedido) {
        return porta.itens(pedido.tipo(), pedido.pagina(), ITENS);
    }
}
