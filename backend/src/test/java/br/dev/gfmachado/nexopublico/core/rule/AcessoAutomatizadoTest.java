package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AcessoAutomatizadoTest {

    @Test
    void navegadoresContamERobosNao() {
        assertThat(AcessoAutomatizado.eh("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36")).isFalse();
        assertThat(AcessoAutomatizado.eh("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148")).isFalse();

        assertThat(AcessoAutomatizado.eh("Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)")).isTrue();
        assertThat(AcessoAutomatizado.eh("WhatsApp/2.24.1 A")).isTrue();
        assertThat(AcessoAutomatizado.eh("curl/8.9.1")).isTrue();
        assertThat(AcessoAutomatizado.eh("Mozilla/5.0 HeadlessChrome/140.0")).isTrue();
        assertThat(AcessoAutomatizado.eh("")).isTrue();
        assertThat(AcessoAutomatizado.eh(null)).isTrue();
    }
}
