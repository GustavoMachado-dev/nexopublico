package br.dev.gfmachado.nexopublico;

import org.springframework.boot.SpringApplication;

/**
 * Sobe a aplicação com o Postgres embutido, sem Docker: {@code mvnw spring-boot:test-run}. O banco fica em
 * {@link PostgresEmbutido.Desenvolvimento#DIRETORIO} e os arquivos brutos em
 * {@link PostgresEmbutido.Desenvolvimento#BRUTO}, na porta {@link PostgresEmbutido.Desenvolvimento#PORTA}.
 */
public class TestNexopublicoApplication {

	public static void main(String[] args) {
		// Propriedade de sistema, não argumento: o devtools reinicia chamando main de novo com os mesmos args.
		System.setProperty("spring.docker.compose.enabled", "false");
		if (System.getenv("NEXO_DIRETORIO_BRUTO") == null) {
			System.setProperty("nexopublico.arquivos.diretorio-bruto", PostgresEmbutido.Desenvolvimento.BRUTO.toString());
		}
		SpringApplication.from(NexopublicoApplication::main).with(PostgresEmbutido.Desenvolvimento.class).run(args);
	}

}
