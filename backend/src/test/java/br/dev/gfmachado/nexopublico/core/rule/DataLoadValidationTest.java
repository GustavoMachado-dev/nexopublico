package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException.Reason;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataLoadValidationTest {

    private static final Optional<DataLoadValidation.Previous> ANTERIOR =
            Optional.of(new DataLoadValidation.Previous(1000, 900, true, List.of("id", "nome", "valor")));

    @Test
    void colunaExigidaAusenteRecusaPorFormato() {
        assertThatThrownBy(() -> DataLoadValidation.verificarFormato(List.of("id", "valor"), List.of("id", "nome"), ANTERIOR))
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining("Colunas ausentes no arquivo: valor")
                .extracting(e -> ((DataLoadRejectedException) e).motivo()).isEqualTo(Reason.FORMATO);
    }

    @Test
    void colunasNovasOuRetiradasViramAvisoSemRecusar() {
        assertThat(DataLoadValidation.verificarFormato(List.of("id"), List.of("id", "nome", "valor"), ANTERIOR)).isEmpty();
        assertThat(DataLoadValidation.verificarFormato(List.of("id"), List.of("id", "valor", "uf"), ANTERIOR))
                .hasValueSatisfying(a -> assertThat(a).contains("Colunas novas: uf").contains("deixaram de vir (não usadas): nome"));
        assertThat(DataLoadValidation.verificarFormato(List.of("id"), List.of("id", "uf"), Optional.empty())).isEmpty();
    }

    @Test
    void arquivoVazioOuSemNadaGravadoERecusado() {
        assertSanidade(() -> DataLoadValidation.verificarSanidade(0, 0, Optional.empty()), "não tem linhas");
        assertSanidade(() -> DataLoadValidation.verificarSanidade(500, 0, Optional.empty()), "Nenhuma das 500");
        // Poucas linhas e sem base de comparação: não há como julgar, a carga segue.
        assertThatCode(() -> DataLoadValidation.verificarSanidade(10, 0, Optional.empty())).doesNotThrowAnyException();
    }

    @Test
    void arquivoQueEncolheuPelaMetadeERecusado() {
        assertSanidade(() -> DataLoadValidation.verificarSanidade(499, 450, ANTERIOR), "menos da metade das 1000");
        assertThatCode(() -> DataLoadValidation.verificarSanidade(500, 450, ANTERIOR)).doesNotThrowAnyException();
    }

    @Test
    void aproveitamentoQueCaiPelaMetadeERecusado() {
        // Antes: 90% gravadas. Agora 44%: valores que a conversão não reconhece foram descartados.
        assertSanidade(() -> DataLoadValidation.verificarSanidade(1000, 440, ANTERIOR), "Só 44.0% das linhas");
        assertThatCode(() -> DataLoadValidation.verificarSanidade(1000, 460, ANTERIOR)).doesNotThrowAnyException();
        // Com outra versão dos scripts, o aproveitamento não é comparável.
        Optional<DataLoadValidation.Previous> outraVersao = Optional.of(new DataLoadValidation.Previous(1000, 900, false, null));
        assertThatCode(() -> DataLoadValidation.verificarSanidade(1000, 100, outraVersao)).doesNotThrowAnyException();
    }

    private static void assertSanidade(org.assertj.core.api.ThrowableAssert.ThrowingCallable chamada, String trecho) {
        assertThatThrownBy(chamada)
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining(trecho)
                .extracting(e -> ((DataLoadRejectedException) e).motivo()).isEqualTo(Reason.SANIDADE);
    }
}
