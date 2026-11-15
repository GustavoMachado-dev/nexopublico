package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Situação de um alvo da Câmara a partir das verificações mais recentes (da mais nova para a mais antiga):
 *
 *   SEM_DADOS — nenhuma verificação, ou a última é antiga demais (a rotina parou);
 *   FORA      — as {@link #FAILURES_UNTIL_DOWN} últimas falharam;
 *   INSTAVEL  — a última falhou, ou houve falhas entre as recentes;
 *   LENTA     — respondeu, mas a última levou mais que {@link #SLOWNESS};
 *   ONLINE    — respondeu no formato esperado e a tempo.
 *
 * {@code desde} é o início da sequência atual (ex.: desde quando está fora).
 */
public final class SourceStatus {

    public enum State { ONLINE, LENTA, INSTAVEL, FORA, SEM_DADOS }

    public record Result(State estado, OffsetDateTime desde, SourceCheck last, SourceCheck lastOk) {}

    static final int FAILURES_UNTIL_DOWN = 3;
    static final Duration SLOWNESS = Duration.ofSeconds(3);
    /** Sem verificação há mais que isso, a situação é desconhecida. */
    static final Duration VALIDITY = Duration.ofMinutes(30);

    private SourceStatus() {}

    public static Result evaluate(List<SourceCheck> recent, OffsetDateTime now) {
        SourceCheck lastOk = recent.stream().filter(SourceCheck::ok).findFirst().orElse(null);
        if (recent.isEmpty()) return new Result(State.SEM_DADOS, null, null, null);
        SourceCheck last = recent.getFirst();
        if (last.verifiedAt().isBefore(now.minus(VALIDITY))) {
            return new Result(State.SEM_DADOS, last.verifiedAt(), last, lastOk);
        }

        // Início da sequência atual: a verificação mais antiga com o mesmo resultado (ok ou falha) da última.
        OffsetDateTime desde = last.verifiedAt();
        int equal = 0;
        for (SourceCheck v : recent) {
            if (v.ok() != last.ok()) break;
            desde = v.verifiedAt();
            equal++;
        }
        if (!last.ok()) {
            return new Result(equal >= FAILURES_UNTIL_DOWN ? State.FORA : State.INSTAVEL, desde, last, lastOk);
        }
        if (recent.stream().anyMatch(v -> !v.ok())) return new Result(State.INSTAVEL, desde, last, lastOk);
        if (last.latenciaMs() != null && last.latenciaMs() > SLOWNESS.toMillis()) {
            return new Result(State.LENTA, desde, last, lastOk);
        }
        return new Result(State.ONLINE, desde, last, lastOk);
    }
}
