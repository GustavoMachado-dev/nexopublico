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
        assertThat(SourceStatus.evaluate(List.of(), NOW).state()).isEqualTo(State.NO_DATA);
        assertThat(SourceStatus.evaluate(sequence(true), NOW.plusHours(1)).state()).isEqualTo(State.NO_DATA);
    }

    @Test
    void threeConsecutiveFailuresIsDown() {
        SourceStatus.Result r = SourceStatus.evaluate(sequence(false, false, false, true), NOW);
        assertThat(r.state()).isEqualTo(State.DOWN);
        // the oldest of the three failures
        assertThat(r.since()).isEqualTo(NOW.minusMinutes(10));
        assertThat(r.lastOk().verifiedAt()).isEqualTo(NOW.minusMinutes(15));
    }

    @Test
    void isolatedOrRecentFailureIsUnstable() {
        assertThat(SourceStatus.evaluate(sequence(false, true), NOW).state()).isEqualTo(State.UNSTABLE);
        assertThat(SourceStatus.evaluate(sequence(true, true, false, true), NOW).state()).isEqualTo(State.UNSTABLE);
    }

    @Test
    void slowOrNormalResponse() {
        assertThat(SourceStatus.evaluate(sequence(true, true), NOW).state()).isEqualTo(State.ONLINE);
        List<SourceCheck> slow = new ArrayList<>(sequence(true));
        slow.set(0, new SourceCheck(SourceCheck.Target.API, NOW, true, 200, 4500, null, null));
        assertThat(SourceStatus.evaluate(slow, NOW).state()).isEqualTo(State.SLOW);
    }

    /** Checks every 5 minutes, from the newest ({@link #NOW}) to the oldest. */
    private static List<SourceCheck> sequence(boolean... ok) {
        List<SourceCheck> items = new ArrayList<>();
        for (int i = 0; i < ok.length; i++) {
            items.add(new SourceCheck(SourceCheck.Target.API, NOW.minusMinutes(5L * i), ok[i],
                    ok[i] ? 200 : null, 200, null, ok[i] ? null : "Sem resposta"));
        }
        return items;
    }
}
