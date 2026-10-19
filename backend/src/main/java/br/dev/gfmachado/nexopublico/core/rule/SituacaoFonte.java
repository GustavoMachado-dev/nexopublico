package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;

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
public final class SituacaoFonte {

    public enum Estado { ONLINE, LENTA, INSTAVEL, FORA, SEM_DADOS }

    public record Resultado(Estado estado, OffsetDateTime desde, VerificacaoFonte ultima, VerificacaoFonte ultimaOk) {}

    static final int FALHAS_PARA_FORA = 3;
    static final Duration LENTIDAO = Duration.ofSeconds(3);
    /** Sem verificação há mais que isso, a situação é desconhecida. */
    static final Duration VALIDADE = Duration.ofMinutes(30);

    private SituacaoFonte() {}

    public static Resultado avaliar(List<VerificacaoFonte> recentes, OffsetDateTime agora) {
        VerificacaoFonte ultimaOk = recentes.stream().filter(VerificacaoFonte::ok).findFirst().orElse(null);
        if (recentes.isEmpty()) return new Resultado(Estado.SEM_DADOS, null, null, null);
        VerificacaoFonte ultima = recentes.getFirst();
        if (ultima.verificadaEm().isBefore(agora.minus(VALIDADE))) {
            return new Resultado(Estado.SEM_DADOS, ultima.verificadaEm(), ultima, ultimaOk);
        }

        // Início da sequência atual: a verificação mais antiga com o mesmo resultado (ok ou falha) da última.
        OffsetDateTime desde = ultima.verificadaEm();
        int iguais = 0;
        for (VerificacaoFonte v : recentes) {
            if (v.ok() != ultima.ok()) break;
            desde = v.verificadaEm();
            iguais++;
        }
        if (!ultima.ok()) {
            return new Resultado(iguais >= FALHAS_PARA_FORA ? Estado.FORA : Estado.INSTAVEL, desde, ultima, ultimaOk);
        }
        if (recentes.stream().anyMatch(v -> !v.ok())) return new Resultado(Estado.INSTAVEL, desde, ultima, ultimaOk);
        if (ultima.latenciaMs() != null && ultima.latenciaMs() > LENTIDAO.toMillis()) {
            return new Resultado(Estado.LENTA, desde, ultima, ultimaOk);
        }
        return new Resultado(Estado.ONLINE, desde, ultima, ultimaOk);
    }
}
