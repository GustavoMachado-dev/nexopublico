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

    /** @param term Null = a última legislatura do deputado. */
    public record Input(int id, Integer term) {}

    private final DeputyQueryPort port;

    public FindDeputyProfileUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public DeputyQueries.ComparedProfile execute(Input input) {
        DeputyQueries.Profile profile = port.profile(input.id(), input.term())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", input.id()));
        DeputyQueries.Medians chamber = port.medians(profile.term(), null);
        DeputyQueries.Mandate mandate = profile.currentMandate();
        DeputyQueries.Medians party = mandate != null && mandate.party() != null
                && mandate.term() == profile.term()
                ? port.medians(profile.term(), mandate.party()) : null;
        return new DeputyQueries.ComparedProfile(profile, chamber, party);
    }
}
