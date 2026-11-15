package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.UsageProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfilePolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 21);
    private static final LocalDate ADULT = LocalDate.of(1990, 5, 17);

    @Test
    void normalizesNameAndState() {
        var p = ProfilePolicy.validate("  João   D’Ávila-Neto  ", ADULT, " ba", "ESTUDANTE", TODAY);
        assertThat(p.name()).isEqualTo("João D’Ávila-Neto");
        assertThat(p.stateCode()).isEqualTo("BA");
        assertThat(p.profile()).isEqualTo(UsageProfile.ESTUDANTE);
    }

    @ParameterizedTest(name = "nome \"{0}\" recusado")
    @CsvSource(nullValues = "NULO", value = {"NULO", "''", "Maria", "Ma Li 3", "<script> x", "@ Silva"})
    void rejectsIncompleteOrSymbolName(String fullName) {
        assertThatThrownBy(() -> ProfilePolicy.validate(fullName, ADULT, "SP", "OUTRO", TODAY))
                .isInstanceOfSatisfying(InvalidDataException.class, e -> assertThat(e.field()).isEqualTo("nome"));
    }

    @Test
    void minimumAgeCountedOnBirthday() {
        assertThat(ProfilePolicy.validate("Ana Lima", TODAY.minusYears(ProfilePolicy.MIN_AGE), "SP", "OUTRO", TODAY)).isNotNull();
        assertThatThrownBy(() -> ProfilePolicy.validate("Ana Lima", TODAY.minusYears(ProfilePolicy.MIN_AGE).plusDays(1), "SP", "OUTRO", TODAY))
                .isInstanceOfSatisfying(InvalidDataException.class, e -> assertThat(e.field()).isEqualTo("nascimento"));
        assertThatThrownBy(() -> ProfilePolicy.validate("Ana Lima", TODAY.plusDays(1), "SP", "OUTRO", TODAY))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> ProfilePolicy.validate("Ana Lima", LocalDate.of(1890, 1, 1), "SP", "OUTRO", TODAY))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void rejectsOutOfRangeStateAndProfile() {
        assertThatThrownBy(() -> ProfilePolicy.validate("Ana Lima", ADULT, "XX", "OUTRO", TODAY))
                .isInstanceOfSatisfying(InvalidDataException.class, e -> assertThat(e.field()).isEqualTo("uf"));
        assertThatThrownBy(() -> ProfilePolicy.validate("Ana Lima", ADULT, "SP", "estudante", TODAY))
                .isInstanceOfSatisfying(InvalidDataException.class, e -> assertThat(e.field()).isEqualTo("perfil"));
    }
}
