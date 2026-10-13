package br.dev.gfmachado.nexopublico;

import org.springframework.boot.SpringApplication;

import java.util.stream.Stream;

/**
 * Sobe a aplicação com o Postgres embutido, sem Docker: {@code mvnw spring-boot:test-run}. O banco fica em
 * {@link PostgresEmbutido.Desenvolvimento#DIRETORIO}, na porta {@link PostgresEmbutido.Desenvolvimento#PORTA}.
 */
public class TestNexopublicoApplication {

	public static void main(String[] args) {
		String[] argumentos = Stream.concat(Stream.of("--spring.docker.compose.enabled=false"), Stream.of(args))
				.toArray(String[]::new);
		SpringApplication.from(NexopublicoApplication::main).with(PostgresEmbutido.Desenvolvimento.class).run(argumentos);
	}

}
