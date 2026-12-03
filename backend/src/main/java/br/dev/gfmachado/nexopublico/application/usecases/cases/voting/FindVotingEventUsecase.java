package br.dev.gfmachado.nexopublico.application.usecases.cases.voting;

import br.dev.gfmachado.nexopublico.application.dto.query.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;
import br.dev.gfmachado.nexopublico.core.port.query.VotingEventQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.VotingCohesion;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Detail of a voting event:
 *   1. tally, guidance, per-party tally and individual votes (database)
 *   2. cohesion of each party (Rice index)
 *   3. dissenters: those who voted differently from their own party's Sim/Não guidance
 */
@Component
public class FindVotingEventUsecase implements Usecase<String, AnalyzedVotingEventDTO> {

    /** Votes that can count as dissent; any other vote is never a dissent. */
    private static final Set<String> COUNTED_VOTES = Set.of("Sim", "Não", "Abstenção", "Obstrução");

    private final VotingEventQueryPort port;

    /** Uses the voting event queries to read the detail. */
    public FindVotingEventUsecase(VotingEventQueryPort port) {
        this.port = port;
    }

    /**
     * Reads the voting event before the cohesion of each party and the dissenters. Cohesion and
     * guidance keep the order of the parties in the detail; a party without a Rice index has no
     * cohesion.
     *
     * @throws ResourceNotFoundException (404) when the voting event does not exist
     */
    @Override
    public AnalyzedVotingEventDTO execute(String id) {
        VotingEventQueries.Detail d = (port.detail(id)
            .orElseThrow(() -> new ResourceNotFoundException("votação", id))
        );

        Map<String, Double> cohesion = new LinkedHashMap<>();
        Map<String, String> partyGuidance = new LinkedHashMap<>();

        for (VotingEventQueries.PartyVoteTally p : d.parties()) {
            Double rice = VotingCohesion.rice(p.yes(), p.no());

            if (rice != null) {
                cohesion.put(p.acronym(), rice);
            }

            if ("Sim".equals(p.guidance()) || "Não".equals(p.guidance())) {
                partyGuidance.put(p.acronym(), p.guidance());
            }
        }

        List<VotingEventQueries.IndividualVote> dissenters = (d.votes()
            .stream()
            .filter(v -> COUNTED_VOTES.contains(v.vote()))
            .filter(v -> dissents(v, partyGuidance))
            .toList()
        );

        return new AnalyzedVotingEventDTO(d, cohesion, dissenters);
    }

    /** Checks whether the vote differs from the Sim/Não guidance of the voter's own party. */
    private static boolean dissents(VotingEventQueries.IndividualVote v, Map<String, String> partyGuidance) {
        String guidance = partyGuidance.get(v.party());
        return guidance != null && !guidance.equals(v.vote());
    }
}
