package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AutomatedAccessTest {

    @Test
    void browsersCountAndBotsDoNot() {
        assertThat(AutomatedAccess.is("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36")).isFalse();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148")).isFalse();

        assertThat(AutomatedAccess.is("Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)")).isTrue();
        assertThat(AutomatedAccess.is("WhatsApp/2.24.1 A")).isTrue();
        assertThat(AutomatedAccess.is("k6/0.54.0 (https://k6.io/)")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (Linux; Android 7.0; Lenovo K6 Power) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")).isFalse();
        assertThat(AutomatedAccess.is("curl/8.9.1")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 HeadlessChrome/140.0")).isTrue();
        assertThat(AutomatedAccess.is("")).isTrue();
        assertThat(AutomatedAccess.is(null)).isTrue();
    }
}
