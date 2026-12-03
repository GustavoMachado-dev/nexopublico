package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import com.fasterxml.jackson.annotation.JsonValue;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Status of a Chamber target based on the most recent checks (newest first):
 *
 *   NO_DATA   — no checks, or the last one is too old (the job stopped);
 *   DOWN      — the last {@link #FAILURES_UNTIL_DOWN} checks failed;
 *   UNSTABLE  — the last one failed, or there were failures among the recent ones;
 *   SLOW      — it responded, but the last one took longer than {@link #SLOWNESS};
 *   ONLINE    — it responded in the expected format and in time.
 *
 * {@code since} is the start of the current streak (e.g. since when it has been down).
 */
public final class SourceStatus {

    public enum State implements CodedEnum {
        ONLINE("ONLINE"), SLOW("LENTA"), UNSTABLE("INSTAVEL"), DOWN("FORA"), NO_DATA("SEM_DADOS");

        private final String code;

        State(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static State fromCode(String code) { return CodedEnum.fromCode(State.class, code); }
    }

    public record Result(State state, OffsetDateTime since, SourceCheck last, SourceCheck lastOk) {}

    static final int FAILURES_UNTIL_DOWN = 3;
    static final Duration SLOWNESS = Duration.ofSeconds(3);
    /** With no check for longer than this, the status is unknown. */
    static final Duration VALIDITY = Duration.ofMinutes(30);

    private SourceStatus() {}

    /** Status of the target from its most recent checks (newest first), as of {@code now}. */
    public static Result evaluate(List<SourceCheck> recent, OffsetDateTime now) {
        /** Most recent successful check, if any. */
        SourceCheck lastOk = recent.stream()
            .filter(SourceCheck::ok)
            .findFirst()
        .orElse(null);

        if (recent.isEmpty()) return new Result(State.NO_DATA, null, null, null);

        SourceCheck last = recent.getFirst();

        /** Last check too old: the job stopped and the status is unknown. */
        if (last.verifiedAt().isBefore(now.minus(VALIDITY))) {
            return new Result(State.NO_DATA, last.verifiedAt(), last, lastOk);
        }

        /** Current streak: the most recent checks with the same result (ok or failure) as the last one. */
        List<SourceCheck> streak = recent.stream()
            .takeWhile(v -> v.ok() == last.ok())
        .toList();

        /** Start of the streak: its oldest check. */
        OffsetDateTime since = streak.getLast().verifiedAt();
        int equal = streak.size();

        /** Failing: down after {@link #FAILURES_UNTIL_DOWN} failures in a row, unstable before that. */
        if (!last.ok()) {
            return new Result(equal >= FAILURES_UNTIL_DOWN ? State.DOWN : State.UNSTABLE, since, last, lastOk);
        }

        /** Responding, but with failures among the recent checks. */
        if (recent.stream().anyMatch(v -> !v.ok())) return new Result(State.UNSTABLE, since, last, lastOk);

        /** Responding, but the last check took too long. */
        if (last.latencyMs() != null && last.latencyMs() > SLOWNESS.toMillis()) {
            return new Result(State.SLOW, since, last, lastOk);
        }

        return new Result(State.ONLINE, since, last, lastOk);
    }
}
