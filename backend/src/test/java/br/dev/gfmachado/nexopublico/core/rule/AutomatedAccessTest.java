package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AutomatedAccessTest {

    @Test
    void navegadoresContamERobosNao() {
        assertThat(AutomatedAccess.eh("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36")).isFalse();
        assertThat(AutomatedAccess.eh("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148")).isFalse();

        assertThat(AutomatedAccess.eh("Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)")).isTrue();
        assertThat(AutomatedAccess.eh("WhatsApp/2.24.1 A")).isTrue();
        assertThat(AutomatedAccess.eh("curl/8.9.1")).isTrue();
        assertThat(AutomatedAccess.eh("Mozilla/5.0 HeadlessChrome/140.0")).isTrue();
        assertThat(AutomatedAccess.eh("")).isTrue();
        assertThat(AutomatedAccess.eh(null)).isTrue();
    }
}
