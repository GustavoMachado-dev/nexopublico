package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SalDiarioTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 17);
    private static final String UA = "Mozilla/5.0 Firefox/140.0";

    @Test
    void mesmoNavegadorNoMesmoDiaTemOMesmoHash() {
        SalDiario sal = new SalDiario();
        SalDiario.Resultado primeira = sal.identificar(HOJE, "200.1.2.3", UA);
        SalDiario.Resultado segunda = sal.identificar(HOJE, "200.1.2.3", UA);

        assertThat(primeira.salNovo()).isTrue();
        assertThat(segunda.salNovo()).isFalse();
        assertThat(segunda.hash()).isEqualTo(primeira.hash()).hasSize(32);
        assertThat(sal.identificar(HOJE, "200.1.2.4", UA).hash()).isNotEqualTo(primeira.hash());
        assertThat(sal.identificar(HOJE, "200.1.2.3", UA + " ").hash()).isNotEqualTo(primeira.hash());
    }

    @Test
    void noDiaSeguinteOSalMudaENaoHaComoLigarAsVisitas() {
        SalDiario sal = new SalDiario();
        byte[] hoje = sal.identificar(HOJE, "200.1.2.3", UA).hash();
        SalDiario.Resultado amanha = sal.identificar(HOJE.plusDays(1), "200.1.2.3", UA);

        assertThat(amanha.salNovo()).isTrue();
        assertThat(amanha.hash()).isNotEqualTo(hoje);
    }
}
