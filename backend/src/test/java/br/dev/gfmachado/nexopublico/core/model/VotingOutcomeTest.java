package br.dev.gfmachado.nexopublico.core.model;

import org.junit.jupiter.api.Test;

import static br.dev.gfmachado.nexopublico.core.model.VotingOutcome.*;
import static org.assertj.core.api.Assertions.assertThat;

class VotingOutcomeTest {

    @Test
    void providedApprovalOverridesDescription() {
        assertThat(from(true, "Mantido o texto.")).isEqualTo(APROVADA);
        assertThat(from(false, "Aprovado o requerimento.")).isEqualTo(REJEITADA);
    }

    @Test
    void withoutApprovalUsesDescription() {
        assertThat(from(null, "Mantido o texto. Sim: 286; Não: 116; Total: 402.")).isEqualTo(TEXTO_MANTIDO);
        assertThat(from(null, "Suprimido o texto. Sim: 120; Não: 300.")).isEqualTo(TEXTO_SUPRIMIDO);
        assertThat(from(null, "  Aprovada a Subemenda Substitutiva Global")).isEqualTo(APROVADA);
        assertThat(from(null, "Rejeitado o Requerimento.")).isEqualTo(REJEITADA);
    }

    @Test
    void withoutInformationStaysUnknown() {
        assertThat(from(null, null)).isNull();
        assertThat(from(null, "")).isNull();
        assertThat(from(null, "Votação nominal do requerimento")).isNull();
    }

    @Test
    void filterParameter() {
        assertThat(fromParameter("texto-mantido")).isEqualTo(TEXTO_MANTIDO);
        assertThat(fromParameter("aprovada")).isEqualTo(APROVADA);
        assertThat(fromParameter(null)).isNull();
    }
}
