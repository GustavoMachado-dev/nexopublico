package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class UnsubscribeTokenTest {

    private static final byte[] SECRET = "segredo-com-mais-de-32-caracteres-aqui".getBytes(StandardCharsets.UTF_8);

    @Test
    void matchesOnlyForCorrectAccountAndSecret() {
        String token = UnsubscribeToken.generate(SECRET, 42);
        assertThat(token).matches("[A-Za-z0-9_-]{22}");
        assertThat(UnsubscribeToken.matches(SECRET, 42, token)).isTrue();
        assertThat(UnsubscribeToken.matches(SECRET, 43, token)).isFalse();
        assertThat(UnsubscribeToken.matches("outro-segredo-com-mais-de-32-caracteres".getBytes(StandardCharsets.UTF_8), 42, token)).isFalse();
    }

    @Test
    void malformedTokenDoesNotMatch() {
        assertThat(UnsubscribeToken.matches(SECRET, 42, null)).isFalse();
        assertThat(UnsubscribeToken.matches(SECRET, 42, "%%%")).isFalse();
        assertThat(UnsubscribeToken.matches(SECRET, 42, "a".repeat(100))).isFalse();
    }
}
