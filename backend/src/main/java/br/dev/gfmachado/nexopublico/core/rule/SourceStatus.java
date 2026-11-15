package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Situação de um alvo da Câmara a partir das verificações mais recentes (da mais nova para a mais antiga):
 *
 *   SEM_DADOS — nenhuma verificação, ou a última é antiga demais (a rotina parou);
 *   FORA      — as {@link #FALHAS_PARA_FORA} últimas falharam;
 *   INSTAVEL  — a última falhou, ou houve falhas entre as recentes;
 *   LENTA     — respondeu, mas a última levou mais que {@link #LENTIDAO};
 *   ONLINE    — respondeu no formato esperado e a tempo.
 *
 * {@code desde} é o início da sequência atual (ex.: desde quando está fora).
 */
public final class SourceStatus {

    public enum State { ONLINE, LENTA, INSTAVEL, FORA, SEM_DADOS }

    public record Result(State estado, OffsetDateTime desde, SourceCheck ultima, SourceCheck ultimaOk) {}

    static final int FALHAS_PARA_FORA = 3;
    static final Duration LENTIDAO = Duration.ofSeconds(3);
    /** Sem verificação há mais que isso, a situação é desconhecida. */
    static final Duration VALIDADE = Duration.ofMinutes(30);

    private SourceStatus() {}

    public static Result avaliar(List<SourceCheck> recentes, OffsetDateTime agora) {
        SourceCheck ultimaOk = recentes.stream().filter(SourceCheck::ok).findFirst().orElse(null);
        if (recentes.isEmpty()) return new Result(State.SEM_DADOS, null, null, null);
        SourceCheck ultima = recentes.getFirst();
        if (ultima.verificadaEm().isBefore(agora.minus(VALIDADE))) {
            return new Result(State.SEM_DADOS, ultima.verificadaEm(), ultima, ultimaOk);
        }

        // Início da sequência atual: a verificação mais antiga com o mesmo resultado (ok ou falha) da última.
        OffsetDateTime desde = ultima.verificadaEm();
        int iguais = 0;
        for (SourceCheck v : recentes) {
            if (v.ok() != ultima.ok()) break;
            desde = v.verificadaEm();
            iguais++;
        }
        if (!ultima.ok()) {
            return new Result(iguais >= FALHAS_PARA_FORA ? State.FORA : State.INSTAVEL, desde, ultima, ultimaOk);
        }
        if (recentes.stream().anyMatch(v -> !v.ok())) return new Result(State.INSTAVEL, desde, ultima, ultimaOk);
        if (ultima.latenciaMs() != null && ultima.latenciaMs() > LENTIDAO.toMillis()) {
            return new Result(State.LENTA, desde, ultima, ultimaOk);
        }
        return new Result(State.ONLINE, desde, ultima, ultimaOk);
    }
}
