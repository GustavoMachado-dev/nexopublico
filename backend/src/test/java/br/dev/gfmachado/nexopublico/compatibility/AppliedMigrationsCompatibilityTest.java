package br.dev.gfmachado.nexopublico.compatibility;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Properties;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Historical migrations remain byte-identical, including filenames and comments. */
class AppliedMigrationsCompatibilityTest {

    static Stream<Arguments> historicalMigrations() throws IOException {
        Properties reference = new Properties();
        try (var input = AppliedMigrationsCompatibilityTest.class.getResourceAsStream("/compatibility/applied-migrations.properties")) {
            assertThat(input).as("Migration hashes captured before translation").isNotNull();
            reference.load(input);
        }
        return reference.stringPropertyNames().stream().sorted().map(name -> arguments(name, reference.getProperty(name)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("historicalMigrations")
    void preservesAppliedMigrationBytes(String filename, String expectedHash) throws IOException, NoSuchAlgorithmException {
        try (var input = getClass().getResourceAsStream("/db/migration/" + filename)) {
            assertThat(input).as("Applied migration must not be removed or renamed: %s", filename).isNotNull();
            String actualHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.readAllBytes()));
            assertThat(actualHash).as("Do not edit an applied migration; add a new one instead: %s", filename).isEqualTo(expectedHash);
        }
    }
}
