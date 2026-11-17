package br.dev.gfmachado.nexopublico.core.model;

import org.junit.jupiter.api.Test;

import static br.dev.gfmachado.nexopublico.core.model.VotingOutcome.*;
import static org.assertj.core.api.Assertions.assertThat;

class VotingOutcomeTest {

    @Test
    void providedApprovalOverridesDescription() {
        assertThat(from(true, "Mantido o texto.")).isEqualTo(APPROVED);
        assertThat(from(false, "Aprovado o requerimento.")).isEqualTo(REJECTED);
    }

    @Test
    void withoutApprovalUsesDescription() {
        assertThat(from(null, "Mantido o texto. Sim: 286; Não: 116; Total: 402.")).isEqualTo(TEXT_KEPT);
        assertThat(from(null, "Suprimido o texto. Sim: 120; Não: 300.")).isEqualTo(TEXT_REMOVED);
        assertThat(from(null, "  Aprovada a Subemenda Substitutiva Global")).isEqualTo(APPROVED);
        assertThat(from(null, "Rejeitado o Requerimento.")).isEqualTo(REJECTED);
    }

    @Test
    void withoutInformationStaysUnknown() {
        assertThat(from(null, null)).isNull();
        assertThat(from(null, "")).isNull();
        assertThat(from(null, "Votação nominal do requerimento")).isNull();
    }

    @Test
    void filterParameter() {
        assertThat(fromParameter("texto-mantido")).isEqualTo(TEXT_KEPT);
        assertThat(fromParameter("aprovada")).isEqualTo(APPROVED);
        assertThat(fromParameter(null)).isNull();
    }
}
