package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.rule.SourceStatus.State;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SourceStatusTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-10-17T12:00:00-03:00");

    @Test
    void withoutChecksOrWithOldCheckCannotTell() {
        assertThat(SourceStatus.evaluate(List.of(), NOW).estado()).isEqualTo(State.SEM_DADOS);
        assertThat(SourceStatus.evaluate(sequencia(true), NOW.plusHours(1)).estado()).isEqualTo(State.SEM_DADOS);
    }

    @Test
    void threeConsecutiveFailuresIsDown() {
        SourceStatus.Result r = SourceStatus.evaluate(sequencia(false, false, false, true), NOW);
        assertThat(r.estado()).isEqualTo(State.FORA);
        assertThat(r.desde()).isEqualTo(NOW.minusMinutes(10)); // a mais antiga das três falhas
        assertThat(r.lastOk().verifiedAt()).isEqualTo(NOW.minusMinutes(15));
    }

    @Test
    void isolatedOrRecentFailureIsUnstable() {
        assertThat(SourceStatus.evaluate(sequencia(false, true), NOW).estado()).isEqualTo(State.INSTAVEL);
        assertThat(SourceStatus.evaluate(sequencia(true, true, false, true), NOW).estado()).isEqualTo(State.INSTAVEL);
    }

    @Test
    void slowOrNormalResponse() {
        assertThat(SourceStatus.evaluate(sequencia(true, true), NOW).estado()).isEqualTo(State.ONLINE);
        List<SourceCheck> slow = new ArrayList<>(sequencia(true));
        slow.set(0, new SourceCheck(SourceCheck.Target.API, NOW, true, 200, 4500, null, null));
        assertThat(SourceStatus.evaluate(slow, NOW).estado()).isEqualTo(State.LENTA);
    }

    /** Verificações a cada 5 minutos, da mais nova (AGORA) para a mais antiga. */
    private static List<SourceCheck> sequencia(boolean... ok) {
        List<SourceCheck> items = new ArrayList<>();
        for (int i = 0; i < ok.length; i++) {
            items.add(new SourceCheck(SourceCheck.Target.API, NOW.minusMinutes(5L * i), ok[i],
                    ok[i] ? 200 : null, 200, null, ok[i] ? null : "Sem resposta"));
        }
        return items;
    }
}
