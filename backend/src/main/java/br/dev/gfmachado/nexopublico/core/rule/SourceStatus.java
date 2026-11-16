package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Status of a Chamber target based on the most recent checks (newest first):
 *
 *   SEM_DADOS — no checks, or the last one is too old (the job stopped);
 *   FORA      — the last {@link #FAILURES_UNTIL_DOWN} checks failed;
 *   INSTAVEL  — the last one failed, or there were failures among the recent ones;
 *   LENTA     — it responded, but the last one took longer than {@link #SLOWNESS};
 *   ONLINE    — it responded in the expected format and in time.
 *
 * {@code since} is the start of the current streak (e.g. since when it has been down).
 */
public final class SourceStatus {

    public enum State { ONLINE, LENTA, INSTAVEL, FORA, SEM_DADOS }

    public record Result(State state, OffsetDateTime since, SourceCheck last, SourceCheck lastOk) {}

    static final int FAILURES_UNTIL_DOWN = 3;
    static final Duration SLOWNESS = Duration.ofSeconds(3);
    /** With no check for longer than this, the status is unknown. */
    static final Duration VALIDITY = Duration.ofMinutes(30);

    private SourceStatus() {}

    public static Result evaluate(List<SourceCheck> recent, OffsetDateTime now) {
        SourceCheck lastOk = recent.stream().filter(SourceCheck::ok).findFirst().orElse(null);
        if (recent.isEmpty()) return new Result(State.SEM_DADOS, null, null, null);
        SourceCheck last = recent.getFirst();
        if (last.verifiedAt().isBefore(now.minus(VALIDITY))) {
            return new Result(State.SEM_DADOS, last.verifiedAt(), last, lastOk);
        }

        // Start of the current streak: the oldest check with the same result (ok or failure) as the last one.
        OffsetDateTime since = last.verifiedAt();
        int equal = 0;
        for (SourceCheck v : recent) {
            if (v.ok() != last.ok()) break;
            since = v.verifiedAt();
            equal++;
        }
        if (!last.ok()) {
            return new Result(equal >= FAILURES_UNTIL_DOWN ? State.FORA : State.INSTAVEL, since, last, lastOk);
        }
        if (recent.stream().anyMatch(v -> !v.ok())) return new Result(State.INSTAVEL, since, last, lastOk);
        if (last.latencyMs() != null && last.latencyMs() > SLOWNESS.toMillis()) {
            return new Result(State.LENTA, since, last, lastOk);
        }
        return new Result(State.ONLINE, since, last, lastOk);
    }
}
