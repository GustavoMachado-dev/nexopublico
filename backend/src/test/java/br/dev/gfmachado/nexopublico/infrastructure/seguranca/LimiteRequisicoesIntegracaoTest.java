package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contexto próprio (limite ligado e pequeno), para não esgotar as fichas dos outros testes. */
@TestPropertySource(properties = {
        "nexopublico.limite.habilitado=true",
        "nexopublico.limite.rajada=3",
        "nexopublico.limite.por-minuto=1"})
class LimiteRequisicoesIntegracaoTest extends IntegracaoTest {

    @Test
    void excessoDeRequisicoesDa429ComRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/sobre/dados")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/sobre/dados"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));

        // O limite vale só para /api.
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
