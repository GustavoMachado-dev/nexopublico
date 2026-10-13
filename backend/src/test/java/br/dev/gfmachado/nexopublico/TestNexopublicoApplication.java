package br.dev.gfmachado.nexopublico;

import org.springframework.boot.SpringApplication;

public class TestNexopublicoApplication {

	public static void main(String[] args) {
		SpringApplication.from(NexopublicoApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
