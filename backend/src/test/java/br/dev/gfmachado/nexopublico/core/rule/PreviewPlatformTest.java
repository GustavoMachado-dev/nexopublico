package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PreviewPlatformTest {

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "WhatsApp/2.23.20.0                                                         | whatsapp",
            "TelegramBot (like TwitterBot)                                              | telegram",
            "Mozilla/5.0 (compatible; Discordbot/2.0; +https://discordapp.com)          | discord",
            "Slackbot-LinkExpanding 1.0 (+https://api.slack.com/robots)                 | slack",
            "LinkedInBot/1.0 (compatible; Mozilla/5.0; Apache-HttpClient +http://www.linkedin.com) | linkedin",
            "Twitterbot/1.0                                                             | x",
            "Mozilla/5.0 (compatible; Bluesky Cardyb/1.1; +mailto:support@bsky.app)    | bluesky",
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php) | facebook",
            "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)  | google",
            "Mozilla/5.0 (compatible; bingbot/2.0; +http://www.bing.com/bingbot.htm)   | bing",
            "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0    | outra",
    })
    void identifies(String userAgent, String expected) {
        assertThat(PreviewPlatform.from(userAgent)).isEqualTo(expected);
    }

    @Test
    void withoutUserAgentIsOther() {
        assertThat(PreviewPlatform.from(null)).isEqualTo(PreviewPlatform.OTHER);
        assertThat(PreviewPlatform.from(" ")).isEqualTo(PreviewPlatform.OTHER);
    }

    @Test
    void accessDetailComesFromFiniteSets() {
        assertThat(FileAccess.detalhe("imagem", "qualquer", "WhatsApp/2.23")).contains("whatsapp");
        assertThat(FileAccess.detalhe("sitemap", null, "Googlebot/2.1")).contains("google");
        assertThat(FileAccess.detalhe("feed", "tema", null)).contains("tema");
        assertThat(FileAccess.detalhe("feed", "inventado", null)).isEmpty();
        assertThat(FileAccess.detalhe("download", "despesas", null)).isEqualTo(Optional.empty());
        assertThat(FileAccess.detalhe(null, null, null)).isEmpty();
    }
}
