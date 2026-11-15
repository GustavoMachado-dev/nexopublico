package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class VisitOriginTest {

    @ParameterizedTest(name = "{0} → \"{1}\"")
    @CsvSource(delimiter = '|', nullValues = "NULO", value = {
            "https://www.google.com/                       | google.com",
            "https://L.FACEBOOK.COM/l.php?u=x              | l.facebook.com",
            "http://g1.globo.com:8080/politica/noticia.html | g1.globo.com",
            "https://t.co/abc                               | t.co",
            "https://xn--caf-dma.com.br/                    | xn--caf-dma.com.br",
            "https://exemplo.com.br./                       | exemplo.com.br",
            "NULO                                           | ''",
            "'   '                                          | ''",
            "android-app://com.google.android.gm/           | ''",
            "ftp://exemplo.com/                             | ''",
            "https://200.1.2.3/pagina                       | ''",
            "https://[2001:db8::1]/                         | ''",
            "https://localhost/                             | ''",
            "não é uma url                                  | ''",
            "https://exem_plo.com/                          | ''",
            "https://-exemplo.com/                          | ''",
    })
    void normalizes(String referer, String expected) {
        assertThat(VisitOrigin.from(referer)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"https://*.com/", "https://a..com/"})
    void neverReturnsOthersMarker(String referer) {
        assertThat(VisitOrigin.from(referer)).isNotEqualTo(VisitOrigin.OTHERS);
    }
}
