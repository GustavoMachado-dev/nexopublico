package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.rule.SourceStatus.State;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SourceStatusTest {

    private static final OffsetDateTime AGORA = OffsetDateTime.parse("2026-10-17T12:00:00-03:00");

    @Test
    void semVerificacoesOuComVerificacaoAntigaNaoHaComoDizer() {
        assertThat(SourceStatus.avaliar(List.of(), AGORA).estado()).isEqualTo(State.SEM_DADOS);
        assertThat(SourceStatus.avaliar(sequencia(true), AGORA.plusHours(1)).estado()).isEqualTo(State.SEM_DADOS);
    }

    @Test
    void tresFalhasSeguidasEFora() {
        SourceStatus.Result r = SourceStatus.avaliar(sequencia(false, false, false, true), AGORA);
        assertThat(r.estado()).isEqualTo(State.FORA);
        assertThat(r.desde()).isEqualTo(AGORA.minusMinutes(10)); // a mais antiga das três falhas
        assertThat(r.ultimaOk().verificadaEm()).isEqualTo(AGORA.minusMinutes(15));
    }

    @Test
    void falhaIsoladaOuRecenteEInstavel() {
        assertThat(SourceStatus.avaliar(sequencia(false, true), AGORA).estado()).isEqualTo(State.INSTAVEL);
        assertThat(SourceStatus.avaliar(sequencia(true, true, false, true), AGORA).estado()).isEqualTo(State.INSTAVEL);
    }

    @Test
    void respostaLentaOuNormal() {
        assertThat(SourceStatus.avaliar(sequencia(true, true), AGORA).estado()).isEqualTo(State.ONLINE);
        List<SourceCheck> lenta = new ArrayList<>(sequencia(true));
        lenta.set(0, new SourceCheck(SourceCheck.Target.API, AGORA, true, 200, 4500, null, null));
        assertThat(SourceStatus.avaliar(lenta, AGORA).estado()).isEqualTo(State.LENTA);
    }

    /** Verificações a cada 5 minutos, da mais nova (AGORA) para a mais antiga. */
    private static List<SourceCheck> sequencia(boolean... ok) {
        List<SourceCheck> lista = new ArrayList<>();
        for (int i = 0; i < ok.length; i++) {
            lista.add(new SourceCheck(SourceCheck.Target.API, AGORA.minusMinutes(5L * i), ok[i],
                    ok[i] ? 200 : null, 200, null, ok[i] ? null : "Sem resposta"));
        }
        return lista;
    }
}
