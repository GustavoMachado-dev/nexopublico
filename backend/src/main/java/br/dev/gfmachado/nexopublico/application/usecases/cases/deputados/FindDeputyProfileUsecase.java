package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Profile do deputado com as métricas da legislatura e, para dar contexto, as medianas da Câmara e do
 * partido atual na mesma legislatura.
 */
@Component
public class FindDeputyProfileUsecase implements Usecase<FindDeputyProfileUsecase.Input, DeputyQueries.ComparedProfile> {

    /** @param legislatura Null = a última legislatura do deputado. */
    public record Input(int id, Integer legislatura) {}

    private final DeputyQueryPort porta;

    public FindDeputyProfileUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public DeputyQueries.ComparedProfile executar(Input pedido) {
        DeputyQueries.Profile perfil = porta.perfil(pedido.id(), pedido.legislatura())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", pedido.id()));
        DeputyQueries.Medians camara = porta.medianas(perfil.legislatura(), null);
        DeputyQueries.Mandate mandato = perfil.mandatoAtual();
        DeputyQueries.Medians partido = mandato != null && mandato.partido() != null
                && mandato.legislatura() == perfil.legislatura()
                ? porta.medianas(perfil.legislatura(), mandato.partido()) : null;
        return new DeputyQueries.ComparedProfile(perfil, camara, partido);
    }
}
