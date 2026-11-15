package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.query.IndexQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Uma página do índice de um tipo, com {@value #ITENS} itens: o sitemap precisa de todos os ids, e as listagens
 * públicas paginam em 50. Por isso o índice só é exposto em /interno, para o servidor do site.
 */
@Component
public class ListIndexUsecase implements Usecase<ListIndexUsecase.Input, List<IndexQueries.Item>> {

    public static final int ITEMS = 10_000;

    public record Input(IndexKind tipo, int pagina) {}

    private final IndexQueryPort port;

    public ListIndexUsecase(IndexQueryPort port) {
        this.port = port;
    }

    @Override
    public List<IndexQueries.Item> execute(Input pedido) {
        return port.itens(pedido.tipo(), pedido.pagina(), ITEMS);
    }
}
