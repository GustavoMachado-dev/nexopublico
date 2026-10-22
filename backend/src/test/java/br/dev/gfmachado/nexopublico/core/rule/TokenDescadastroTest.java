package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TokenDescadastroTest {

    private static final byte[] SEGREDO = "segredo-com-mais-de-32-caracteres-aqui".getBytes(StandardCharsets.UTF_8);

    @Test
    void confereSoParaAContaESegredoCertos() {
        String token = TokenDescadastro.gerar(SEGREDO, 42);
        assertThat(token).matches("[A-Za-z0-9_-]{22}");
        assertThat(TokenDescadastro.confere(SEGREDO, 42, token)).isTrue();
        assertThat(TokenDescadastro.confere(SEGREDO, 43, token)).isFalse();
        assertThat(TokenDescadastro.confere("outro-segredo-com-mais-de-32-caracteres".getBytes(StandardCharsets.UTF_8), 42, token)).isFalse();
    }

    @Test
    void tokenMalformadoNaoConfere() {
        assertThat(TokenDescadastro.confere(SEGREDO, 42, null)).isFalse();
        assertThat(TokenDescadastro.confere(SEGREDO, 42, "%%%")).isFalse();
        assertThat(TokenDescadastro.confere(SEGREDO, 42, "a".repeat(100))).isFalse();
    }
}
