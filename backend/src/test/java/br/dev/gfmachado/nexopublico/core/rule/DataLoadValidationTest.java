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

    private static final Optional<DataLoadValidation.Previous> PREVIOUS =
            Optional.of(new DataLoadValidation.Previous(1000, 900, true, List.of("id", "nome", "valor")));

    @Test
    void missingRequiredColumnRejectsForFormat() {
        assertThatThrownBy(() -> DataLoadValidation.verifyFormat(List.of("id", "valor"), List.of("id", "nome"), PREVIOUS))
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining("Colunas ausentes no arquivo: valor")
                .extracting(e -> ((DataLoadRejectedException) e).reason()).isEqualTo(Reason.FORMATO);
    }

    @Test
    void addedOrRemovedColumnsWarnWithoutRejecting() {
        assertThat(DataLoadValidation.verifyFormat(List.of("id"), List.of("id", "nome", "valor"), PREVIOUS)).isEmpty();
        assertThat(DataLoadValidation.verifyFormat(List.of("id"), List.of("id", "valor", "uf"), PREVIOUS))
                .hasValueSatisfying(a -> assertThat(a).contains("Colunas novas: uf").contains("deixaram de vir (não usadas): nome"));
        assertThat(DataLoadValidation.verifyFormat(List.of("id"), List.of("id", "uf"), Optional.empty())).isEmpty();
    }

    @Test
    void emptyFileOrNothingWrittenIsRejected() {
        assertSanity(() -> DataLoadValidation.checkSanity(0, 0, Optional.empty()), "não tem linhas");
        assertSanity(() -> DataLoadValidation.checkSanity(500, 0, Optional.empty()), "Nenhuma das 500");
        // Few rows and no baseline for comparison: there is no way to judge, so the data load proceeds.
        assertThatCode(() -> DataLoadValidation.checkSanity(10, 0, Optional.empty())).doesNotThrowAnyException();
    }

    @Test
    void fileShrunkByHalfIsRejected() {
        assertSanity(() -> DataLoadValidation.checkSanity(499, 450, PREVIOUS), "menos da metade das 1000");
        assertThatCode(() -> DataLoadValidation.checkSanity(500, 450, PREVIOUS)).doesNotThrowAnyException();
    }

    @Test
    void yieldDroppingByHalfIsRejected() {
        // Before: 90% written. Now 44%: values the conversion does not recognize were discarded.
        assertSanity(() -> DataLoadValidation.checkSanity(1000, 440, PREVIOUS), "Só 44.0% das linhas");
        assertThatCode(() -> DataLoadValidation.checkSanity(1000, 460, PREVIOUS)).doesNotThrowAnyException();
        // With a different version of the scripts, the yield is not comparable.
        Optional<DataLoadValidation.Previous> otherVersion = Optional.of(new DataLoadValidation.Previous(1000, 900, false, null));
        assertThatCode(() -> DataLoadValidation.checkSanity(1000, 100, otherVersion)).doesNotThrowAnyException();
    }

    private static void assertSanity(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String segment) {
        assertThatThrownBy(call)
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining(segment)
                .extracting(e -> ((DataLoadRejectedException) e).reason()).isEqualTo(Reason.SANIDADE);
    }
}
