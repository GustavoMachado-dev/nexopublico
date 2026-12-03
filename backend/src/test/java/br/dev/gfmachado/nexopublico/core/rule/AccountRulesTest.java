package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure account rules: e-mail, password, code, token and browser description. */
class AccountRulesTest {

    private static final byte[] SECRET = "segredo-com-mais-de-trinta-e-dois-caracteres".getBytes(StandardCharsets.UTF_8);

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', nullValues = "NULO", value = {
            "'  Fulano.Silva@Exemplo.COM.br '  | Fulano.Silva@exemplo.com.br",
            "a+b@x.io                          | a+b@x.io",
            "sem-arroba.com                    | NULO",
            "a@@b.com                          | NULO",
            "a@b                               | NULO",
            ".a@b.com                          | NULO",
            "a..b@b.com                        | NULO",
            "'a b@b.com'                       | NULO",
            "NULO                              | NULO",
    })
    void normalizesEmail(String raw, String expected) {
        assertThat(NormalizedEmail.from(raw).orElse(null)).isEqualTo(expected);
    }

    @Test
    void emailKeyIgnoresCase() {
        assertThat(NormalizedEmail.key("Fulano@exemplo.com")).isEqualTo("fulano@exemplo.com");
    }

    @Test
    void passwordPolicyCountsCharacters() {
        assertThat(PasswordPolicy.problem("curta")).isPresent();
        assertThat(PasswordPolicy.problem("          ")).isPresent();
        // 10 characters with accents
        assertThat(PasswordPolicy.problem("ção-ação-1")).isEmpty();
        assertThat(PasswordPolicy.problem("x".repeat(129))).isPresent();
        assertThat(PasswordPolicy.problem(null)).isPresent();
    }

    @Test
    void codeHasSixDigitsAndMatchesOnlySamePurposeAndTarget() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String c = VerificationCode.generate();
            assertThat(c).matches("\\d{6}");
            seen.add(c);
        }
        assertThat(seen.size()).isGreaterThan(190);

        byte[] h = VerificationCode.hash(SECRET, VerificationPurpose.RECUPERACAO, "42", "123456");
        assertThat(VerificationCode.matches(h, SECRET, VerificationPurpose.RECUPERACAO, "42", " 123456 ")).isTrue();
        assertThat(VerificationCode.matches(h, SECRET, VerificationPurpose.EXCLUSAO, "42", "123456")).isFalse();
        assertThat(VerificationCode.matches(h, SECRET, VerificationPurpose.RECUPERACAO, "43", "123456")).isFalse();
        assertThat(VerificationCode.matches(h, "outro-segredo".getBytes(StandardCharsets.UTF_8), VerificationPurpose.RECUPERACAO, "42", "123456")).isFalse();
        assertThat(VerificationCode.matches(h, SECRET, VerificationPurpose.RECUPERACAO, "42", "12345a")).isFalse();
        assertThat(VerificationCode.matches(h, SECRET, VerificationPurpose.RECUPERACAO, "42", null)).isFalse();
    }

    @Test
    void randomTokenAndStableHash() {
        String t = VerificationCode.token();
        assertThat(t).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(VerificationCode.token()).isNotEqualTo(t);
        assertThat(VerificationCode.hashToken(t)).isEqualTo(VerificationCode.hashToken(t)).hasSize(32);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0 | Firefox em Linux",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/140.0 Safari/537.36 Edg/140.0 | Edge em Windows",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Version/18.0 Mobile Safari/604.1 | Safari em iOS",
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/140.0 Mobile Safari/537.36 | Chrome em Android",
            "curl/8.0 | Navegador desconhecido",
    })
    void describeBrowser(String ua, String expected) {
        assertThat(BrowserDescription.from(ua)).isEqualTo(expected);
    }
}
