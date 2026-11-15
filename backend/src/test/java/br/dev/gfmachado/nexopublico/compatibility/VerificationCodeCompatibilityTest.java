package br.dev.gfmachado.nexopublico.compatibility;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Pending codes issued before identifier translation must still be verifiable. */
class VerificationCodeCompatibilityTest {

    private static final byte[] FIXTURE_SECRET =
            "migration-compatibility-fixture-only-not-a-production-secret".getBytes(StandardCharsets.UTF_8);
    private static final String TARGET = "fixture@example.invalid";
    private static final String CODE = "000123";

    // Captured by running the unchanged reference classes on JDK 21, not by
    // computing an expected HMAC with the implementation under test.
    static Stream<Arguments> referenceCodes() {
        return Stream.of(
                arguments(VerificationPurpose.CADASTRO, "2769da446ffe62791213563e21845fab8c926391f548ae2926c37b506a477f41"),
                arguments(VerificationPurpose.RECUPERACAO, "17bda67a9225085da383078ce6674700dba34a6c936d5cced6b959fe1d815534"),
                arguments(VerificationPurpose.TROCA_EMAIL, "61e23b1adca0f8b5e2a7a47fa95c0c0c46a5b325824d9cb72ac6fd6ef69621f6"),
                arguments(VerificationPurpose.EXCLUSAO, "c83da2fb513a9fd7d6b7674cf00034ee9b6dc36bb29490547adee557b79883c7"));
    }

    @ParameterizedTest
    @MethodSource("referenceCodes")
    void preservesHashesAndAcceptsCodesIssuedByTheReference(VerificationPurpose purpose, String referenceHex) {
        byte[] storedHash = HexFormat.of().parseHex(referenceHex);

        assertThat(VerificationCode.hash(FIXTURE_SECRET, purpose, TARGET, CODE)).isEqualTo(storedHash);
        assertThat(VerificationCode.confere(storedHash, FIXTURE_SECRET, purpose, TARGET, CODE)).isTrue();
        assertThat(VerificationCode.confere(storedHash, FIXTURE_SECRET, purpose, TARGET, "000124")).isFalse();
        assertThat(VerificationCode.confere(storedHash, FIXTURE_SECRET, purpose, "other@example.invalid", CODE)).isFalse();
    }
}
