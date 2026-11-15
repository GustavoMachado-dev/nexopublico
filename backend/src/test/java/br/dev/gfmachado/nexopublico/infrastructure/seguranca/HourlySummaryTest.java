package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Totals por hora do limite de requisições: só saem na hora seguinte e não carregam IPs. */
class HourlySummaryTest {

    private static final long HORA = 3_600_000L;
    private static final long T0 = 1_000 * HORA;

    private final List<HourlySummary.Summary> saida = new ArrayList<>();
    private final HourlySummary resumo = new HourlySummary(saida::add);

    @Test
    void resumoDaHoraSaiNaPrimeiraRequisicaoDaHoraSeguinte() {
        resumo.registrar(T0, "203.0.113.1", true, false);
        resumo.registrar(T0 + 10, "203.0.113.1", true, true);
        resumo.registrar(T0 + 20, "203.0.113.2", false, false);
        resumo.registrar(T0 + HORA - 1, "203.0.113.3", false, true);
        assertThat(saida).isEmpty();

        resumo.registrar(T0 + HORA, "203.0.113.1", true, false);
        assertThat(saida).containsExactly(
                new HourlySummary.Summary(Instant.ofEpochMilli(T0), 2, 2, 3, false, 1, 1, 2));
    }

    @Test
    void horaSeguinteComecaDoZero() {
        resumo.registrar(T0, "203.0.113.1", true, true);
        resumo.registrar(T0 + HORA, "203.0.113.9", false, false);
        resumo.registrar(T0 + 3 * HORA, "203.0.113.9", false, false);
        assertThat(saida).hasSize(2);
        assertThat(saida.get(1)).isEqualTo(
                new HourlySummary.Summary(Instant.ofEpochMilli(T0 + HORA), 0, 1, 1, false, 0, 0, 0));
    }
}
