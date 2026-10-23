package br.dev.gfmachado.nexopublico.core.model;

import org.junit.jupiter.api.Test;

import static br.dev.gfmachado.nexopublico.core.model.ResultadoVotacao.*;
import static org.assertj.core.api.Assertions.assertThat;

class ResultadoVotacaoTest {

    @Test
    void aprovacaoInformadaPrevaleceSobreADescricao() {
        assertThat(de(true, "Mantido o texto.")).isEqualTo(APROVADA);
        assertThat(de(false, "Aprovado o requerimento.")).isEqualTo(REJEITADA);
    }

    @Test
    void semAprovacaoUsaADescricao() {
        assertThat(de(null, "Mantido o texto. Sim: 286; Não: 116; Total: 402.")).isEqualTo(TEXTO_MANTIDO);
        assertThat(de(null, "Suprimido o texto. Sim: 120; Não: 300.")).isEqualTo(TEXTO_SUPRIMIDO);
        assertThat(de(null, "  Aprovada a Subemenda Substitutiva Global")).isEqualTo(APROVADA);
        assertThat(de(null, "Rejeitado o Requerimento.")).isEqualTo(REJEITADA);
    }

    @Test
    void semInformacaoFicaDesconhecido() {
        assertThat(de(null, null)).isNull();
        assertThat(de(null, "")).isNull();
        assertThat(de(null, "Votação nominal do requerimento")).isNull();
    }

    @Test
    void parametroDoFiltro() {
        assertThat(doParametro("texto-mantido")).isEqualTo(TEXTO_MANTIDO);
        assertThat(doParametro("aprovada")).isEqualTo(APROVADA);
        assertThat(doParametro(null)).isNull();
    }
}
