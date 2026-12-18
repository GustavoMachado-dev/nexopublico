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

    @Test
    void botMonitorAndPreviewCountOnlyAsTokens() {
        assertThat(AutomatedAccess.is("Mozilla/5.0 (Linux; Android 10; CUBOT X30) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")).isFalse();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (Linux; Android 8.1.0; CUBOT_POWER Build/O11019) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")).isFalse();

        assertThat(AutomatedAccess.is("Mozilla/5.0 (compatible; bingbot/2.0; +http://www.bing.com/bingbot.htm)")).isTrue();
        assertThat(AutomatedAccess.is("AdsBot-Google (+http://www.google.com/adsbot.html)")).isTrue();
        assertThat(AutomatedAccess.is("TelegramBot (like TwitterBot)")).isTrue();
        assertThat(AutomatedAccess.is("Twitterbot/1.0")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (compatible; Better Uptime Bot Chrome/62.0)")).isTrue();
        assertThat(AutomatedAccess.is("Pingdom.com_bot_version_1.4_(http://www.pingdom.com/)")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (compatible; Site Monitoring; +https://example.com)")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (X11; Linux x86_64) Chrome/120.0 Safari/537.36 Google Web Preview")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (Windows NT 6.1; WOW64) SkypeUriPreview Preview/0.5")).isTrue();
        assertThat(AutomatedAccess.is("Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0 Feedbot")).isTrue();
    }
}
