package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Search única do cabeçalho: deputados, proposições (por texto ou pela identificação, ex.: "PL 1234/2024"),
 * partidos, órgãos, frentes e fornecedores. Textos com menos de 2 caracteres não buscam nada.
 */
@Component
public class GlobalSearchUsecase implements Usecase<GlobalSearchUsecase.Input, ReferenceQueries.GlobalSearch> {

    public record Input(String texto, int limite) {}

    static final int MINIMO = 2;

    private final ReferencesQueryPort porta;

    public GlobalSearchUsecase(ReferencesQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public ReferenceQueries.GlobalSearch executar(Input pedido) {
        if (pedido.texto() == null || pedido.texto().strip().length() < MINIMO) {
            return new ReferenceQueries.GlobalSearch(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }
        return porta.pesquisar(pedido.texto().strip(), pedido.limite());
    }
}
