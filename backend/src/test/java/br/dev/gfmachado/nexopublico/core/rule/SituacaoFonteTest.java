package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.rule.SituacaoFonte.Estado;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SituacaoFonteTest {

    private static final OffsetDateTime AGORA = OffsetDateTime.parse("2026-10-17T12:00:00-03:00");

    @Test
    void semVerificacoesOuComVerificacaoAntigaNaoHaComoDizer() {
        assertThat(SituacaoFonte.avaliar(List.of(), AGORA).estado()).isEqualTo(Estado.SEM_DADOS);
        assertThat(SituacaoFonte.avaliar(sequencia(true), AGORA.plusHours(1)).estado()).isEqualTo(Estado.SEM_DADOS);
    }

    @Test
    void tresFalhasSeguidasEFora() {
        SituacaoFonte.Resultado r = SituacaoFonte.avaliar(sequencia(false, false, false, true), AGORA);
        assertThat(r.estado()).isEqualTo(Estado.FORA);
        assertThat(r.desde()).isEqualTo(AGORA.minusMinutes(10)); // a mais antiga das três falhas
        assertThat(r.ultimaOk().verificadaEm()).isEqualTo(AGORA.minusMinutes(15));
    }

    @Test
    void falhaIsoladaOuRecenteEInstavel() {
        assertThat(SituacaoFonte.avaliar(sequencia(false, true), AGORA).estado()).isEqualTo(Estado.INSTAVEL);
        assertThat(SituacaoFonte.avaliar(sequencia(true, true, false, true), AGORA).estado()).isEqualTo(Estado.INSTAVEL);
    }

    @Test
    void respostaLentaOuNormal() {
        assertThat(SituacaoFonte.avaliar(sequencia(true, true), AGORA).estado()).isEqualTo(Estado.ONLINE);
        List<VerificacaoFonte> lenta = new ArrayList<>(sequencia(true));
        lenta.set(0, new VerificacaoFonte(VerificacaoFonte.Alvo.API, AGORA, true, 200, 4500, null, null));
        assertThat(SituacaoFonte.avaliar(lenta, AGORA).estado()).isEqualTo(Estado.LENTA);
    }

    /** Verificações a cada 5 minutos, da mais nova (AGORA) para a mais antiga. */
    private static List<VerificacaoFonte> sequencia(boolean... ok) {
        List<VerificacaoFonte> lista = new ArrayList<>();
        for (int i = 0; i < ok.length; i++) {
            lista.add(new VerificacaoFonte(VerificacaoFonte.Alvo.API, AGORA.minusMinutes(5L * i), ok[i],
                    ok[i] ? 200 : null, 200, null, ok[i] ? null : "Sem resposta"));
        }
        return lista;
    }
}
