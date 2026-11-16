package br.dev.gfmachado.nexopublico;

import org.springframework.boot.SpringApplication;

/**
 * Starts the application with the embedded Postgres, without Docker: {@code mvnw spring-boot:test-run}. The
 * database lives in {@link EmbeddedPostgresDatabase.Development#DIRECTORY} and the raw files in
 * {@link EmbeddedPostgresDatabase.Development#RAW}, on port {@link EmbeddedPostgresDatabase.Development#PORT}.
 */
public class TestNexopublicoApplication {

	public static void main(String[] args) {
		// System property, not an argument: devtools restarts by calling main again with the same args.
		System.setProperty("spring.docker.compose.enabled", "false");
		if (System.getenv("NEXO_DIRETORIO_BRUTO") == null) {
			System.setProperty("nexopublico.arquivos.diretorio-bruto", EmbeddedPostgresDatabase.Development.RAW.toString());
		}
		SpringApplication.from(NexopublicoApplication::main).with(EmbeddedPostgresDatabase.Development.class).run(args);
	}

}
