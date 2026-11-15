package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultPeriodTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 21);

    @Test
    void anoEOMaisRecenteComDadosSemPassarDoCorrente() {
        assertThat(DefaultPeriod.ano(2025, HOJE)).isEqualTo(2025);
        assertThat(DefaultPeriod.ano(2026, HOJE)).isEqualTo(2026);
        assertThat(DefaultPeriod.ano(2027, HOJE)).isEqualTo(2026);
        assertThat(DefaultPeriod.ano(null, HOJE)).isEqualTo(2026);
    }

    @Test
    void fimEADataMaisRecenteComDados() {
        assertThat(DefaultPeriod.fim(LocalDate.of(2025, 12, 23), HOJE)).isEqualTo(LocalDate.of(2025, 12, 23));
        assertThat(DefaultPeriod.fim(LocalDate.of(2026, 11, 1), HOJE)).isEqualTo(HOJE);
        assertThat(DefaultPeriod.fim(null, HOJE)).isEqualTo(HOJE);
    }

    @Test
    void agendaComEventosFuturosComecaHojeSenaoNaSemanaDoUltimo() {
        assertThat(DefaultPeriod.inicioAgenda(LocalDate.of(2026, 10, 30), HOJE)).isEqualTo(HOJE);
        assertThat(DefaultPeriod.inicioAgenda(HOJE, HOJE)).isEqualTo(HOJE);
        // 22/12/2025 é segunda-feira; 24/12/2025, quarta.
        assertThat(DefaultPeriod.inicioAgenda(LocalDate.of(2025, 12, 24), HOJE)).isEqualTo(LocalDate.of(2025, 12, 22));
        assertThat(DefaultPeriod.inicioAgenda(null, HOJE)).isEqualTo(HOJE);
    }
}
