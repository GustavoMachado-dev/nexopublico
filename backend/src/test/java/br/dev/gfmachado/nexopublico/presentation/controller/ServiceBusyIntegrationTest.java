package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dedicated context with no slots for heavy queries: every new analysis calculation returns 503. */
@TestPropertySource(properties = {"nexopublico.pesadas.simultaneas=0", "nexopublico.pesadas.espera=10ms"})
class ServiceBusyIntegrationTest extends IntegrationTest {

    @Test
    void analysisWithoutSlotReturns503WithRetryAfter() throws Exception {
        for (String route : new String[]{"/api/analises/gargalos", "/api/analises/frentes", "/api/analises/proximidade",
                "/api/analises/outliers", "/api/analises/outliers/lancamentos"}) {
            mvc.perform(get(route).param(route.contains("outliers") || route.contains("gargalos") ? "ano" : "_", String.valueOf(YEAR)))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(header().string("Retry-After", "5"))
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(jsonPath("$.status").value(503));
        }
    }

    @Test
    void regularQueriesDoNotDependOnSlots() throws Exception {
        mvc.perform(get("/api/sobre/dados")).andExpect(status().isOk());
        mvc.perform(get("/api/deputados")).andExpect(status().isOk());
    }
}
