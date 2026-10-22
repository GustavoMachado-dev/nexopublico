package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.PerfilUso;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoliticaPerfilTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 21);
    private static final LocalDate ADULTO = LocalDate.of(1990, 5, 17);

    @Test
    void normalizaNomeEUf() {
        var p = PoliticaPerfil.validar("  João   D’Ávila-Neto  ", ADULTO, " ba", "ESTUDANTE", HOJE);
        assertThat(p.nome()).isEqualTo("João D’Ávila-Neto");
        assertThat(p.uf()).isEqualTo("BA");
        assertThat(p.perfil()).isEqualTo(PerfilUso.ESTUDANTE);
    }

    @ParameterizedTest(name = "nome \"{0}\" recusado")
    @CsvSource(nullValues = "NULO", value = {"NULO", "''", "Maria", "Ma Li 3", "<script> x", "@ Silva"})
    void recusaNomeIncompletoOuComSimbolos(String nome) {
        assertThatThrownBy(() -> PoliticaPerfil.validar(nome, ADULTO, "SP", "OUTRO", HOJE))
                .isInstanceOfSatisfying(DadoInvalidoException.class, e -> assertThat(e.campo()).isEqualTo("nome"));
    }

    @Test
    void idadeMinimaContadaNoDiaDoAniversario() {
        assertThat(PoliticaPerfil.validar("Ana Lima", HOJE.minusYears(PoliticaPerfil.IDADE_MINIMA), "SP", "OUTRO", HOJE)).isNotNull();
        assertThatThrownBy(() -> PoliticaPerfil.validar("Ana Lima", HOJE.minusYears(PoliticaPerfil.IDADE_MINIMA).plusDays(1), "SP", "OUTRO", HOJE))
                .isInstanceOfSatisfying(DadoInvalidoException.class, e -> assertThat(e.campo()).isEqualTo("nascimento"));
        assertThatThrownBy(() -> PoliticaPerfil.validar("Ana Lima", HOJE.plusDays(1), "SP", "OUTRO", HOJE))
                .isInstanceOf(DadoInvalidoException.class);
        assertThatThrownBy(() -> PoliticaPerfil.validar("Ana Lima", LocalDate.of(1890, 1, 1), "SP", "OUTRO", HOJE))
                .isInstanceOf(DadoInvalidoException.class);
    }

    @Test
    void recusaUfEPerfilFora() {
        assertThatThrownBy(() -> PoliticaPerfil.validar("Ana Lima", ADULTO, "XX", "OUTRO", HOJE))
                .isInstanceOfSatisfying(DadoInvalidoException.class, e -> assertThat(e.campo()).isEqualTo("uf"));
        assertThatThrownBy(() -> PoliticaPerfil.validar("Ana Lima", ADULTO, "SP", "estudante", HOJE))
                .isInstanceOfSatisfying(DadoInvalidoException.class, e -> assertThat(e.campo()).isEqualTo("perfil"));
    }
}
