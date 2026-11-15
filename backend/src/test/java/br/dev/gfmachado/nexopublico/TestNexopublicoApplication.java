package br.dev.gfmachado.nexopublico;

import org.springframework.boot.SpringApplication;

/**
 * Sobe a aplicação com o Postgres embutido, sem Docker: {@code mvnw spring-boot:test-run}. O banco fica em
 * {@link EmbeddedPostgresDatabase.Development#DIRETORIO} e os arquivos brutos em
 * {@link EmbeddedPostgresDatabase.Development#BRUTO}, na porta {@link EmbeddedPostgresDatabase.Development#PORTA}.
 */
public class TestNexopublicoApplication {

	public static void main(String[] args) {
		// Propriedade de sistema, não argumento: o devtools reinicia chamando main de novo com os mesmos args.
		System.setProperty("spring.docker.compose.enabled", "false");
		if (System.getenv("NEXO_DIRETORIO_BRUTO") == null) {
			System.setProperty("nexopublico.arquivos.diretorio-bruto", EmbeddedPostgresDatabase.Development.BRUTO.toString());
		}
		SpringApplication.from(NexopublicoApplication::main).with(EmbeddedPostgresDatabase.Development.class).run(args);
	}

}
