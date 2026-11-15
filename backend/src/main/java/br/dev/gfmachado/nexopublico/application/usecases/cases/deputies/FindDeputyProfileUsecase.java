package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Profile do deputado com as métricas da legislatura e, para dar contexto, as medianas da Câmara e do
 * partido atual na mesma legislatura.
 */
@Component
public class FindDeputyProfileUsecase implements Usecase<FindDeputyProfileUsecase.Input, DeputyQueries.ComparedProfile> {

    /** @param legislatura Null = a última legislatura do deputado. */
    public record Input(int id, Integer legislatura) {}

    private final DeputyQueryPort port;

    public FindDeputyProfileUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public DeputyQueries.ComparedProfile execute(Input pedido) {
        DeputyQueries.Profile perfil = port.perfil(pedido.id(), pedido.legislatura())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", pedido.id()));
        DeputyQueries.Medians camara = port.medians(perfil.legislatura(), null);
        DeputyQueries.Mandate mandate = perfil.mandatoAtual();
        DeputyQueries.Medians partido = mandate != null && mandate.partido() != null
                && mandate.legislatura() == perfil.legislatura()
                ? port.medians(perfil.legislatura(), mandate.partido()) : null;
        return new DeputyQueries.ComparedProfile(perfil, camara, partido);
    }
}
