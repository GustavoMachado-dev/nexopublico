package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Deputy profile with the legislative term's metrics and, for context, the medians of the
 * Chamber and of the current party in the same legislative term.
 */
@Component
public class FindDeputyProfileUsecase implements Usecase<FindDeputyProfileUsecase.Input, DeputyQueries.ComparedProfile> {

    /**
     * Carries the deputy's Chamber id and the legislative term.
     *
     * @param term legislative term; null for the deputy's latest one
     */
    public record Input(
        int id,
        Integer term
    ) {}

    private final DeputyQueryPort port;

    /** Uses the deputy queries to read the profile and the medians. */
    public FindDeputyProfileUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    /**
     * Loads the profile before the Chamber medians and the party medians of its term.
     *
     * @throws ResourceNotFoundException (404) when the deputy does not exist
     */
    @Override
    public DeputyQueries.ComparedProfile execute(Input input) {
        DeputyQueries.Profile profile = (port.profile(input.id(), input.term())
            .orElseThrow(() -> new ResourceNotFoundException("deputado", input.id()))
        );

        DeputyQueries.Medians chamber = port.medians(profile.term(), null);
        DeputyQueries.Medians party = partyMedians(profile);

        return new DeputyQueries.ComparedProfile(profile, chamber, party);
    }

    /**
     * Medians of the deputy's current party in the profile's term; null when the current mandate
     * is missing, has no party or belongs to another term.
     */
    private DeputyQueries.Medians partyMedians(DeputyQueries.Profile profile) {
        DeputyQueries.Mandate mandate = profile.currentMandate();
        
        boolean currentParty = (mandate != null
            && mandate.party() != null
            && mandate.term() == profile.term()
        );

        return (currentParty
            ? port.medians(profile.term(), mandate.party())
            : null
        );
    }
}
