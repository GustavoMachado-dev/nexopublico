package br.dev.gfmachado.nexopublico.infrastructure.security;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api is read-only and public; /admin uses HTTP Basic (password "teste" in the test profile). */
class SecurityIntegrationTest extends IntegrationTest {

    @Test
    void publicApiAcceptsReadOnly() throws Exception {
        mvc.perform(get("/api/sobre/dados")).andExpect(status().isOk());
        mvc.perform(post("/api/deputados")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminRequiresCredential() throws Exception {
        mvc.perform(get("/admin/cargas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas").with(httpBasic("admin", "errada"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].recurso").value(hasItem("despesas")));
    }

    @Test
    void adminTriggersLoad() throws Exception {
        // Recalculating the summaries with the same data does not change the dataset of the other tests.
        mvc.perform(post("/admin/cargas/resumos/{ano}", YEAR).with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CONCLUIDA"));
    }

    @Test
    void queueRequiresCredential() throws Exception {
        mvc.perform(get("/admin/cargas/fila")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendentes").isArray())
                .andExpect(jsonPath("$.concluidas").isArray());
    }

    @Test
    void enqueuesAndRunsLoadWithSteps() throws Exception {
        // 202 on enqueue; the summary reload runs in the queue and does not change the dataset of the other tests.
        mvc.perform(post("/admin/cargas/fila")
                        .param("tipo", "resumos").param("valor", String.valueOf(YEAR))
                        .with(httpBasic("admin", "teste")))
                .andExpect(status().isAccepted());

        awaitIdleQueue();
        mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executando").doesNotExist())
                .andExpect(jsonPath("$.concluidas[0].tipo").value("resumos"))
                .andExpect(jsonPath("$.concluidas[0].situacao").value("CONCLUIDA"))
                .andExpect(jsonPath("$.concluidas[0].etapas[0].situacao").value("CONCLUIDA"));
    }

    @Test
    void enqueueInvalidKindRejects() throws Exception {
        mvc.perform(post("/admin/cargas/fila")
                        .param("tipo", "xpto").param("valor", "2024")
                        .with(httpBasic("admin", "teste")))
                .andExpect(status().isBadRequest());
    }

    /** Waits for the queue (a single-thread executor) to become idle again: no task running. */
    private void awaitIdleQueue() throws Exception {
        for (int i = 0; i < 100; i++) {
            String body = mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                    .andReturn().getResponse().getContentAsString();
            if (body.contains("\"executando\":null") && body.contains("\"concluidas\":[{")) return;
            Thread.sleep(100);
        }
        throw new AssertionError("A fila não terminou a tarefa a tempo");
    }

    @Test
    void publicOpenApiDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("NexoPúblico API"))
                // Parameter records (@ParameterObject) show up as separate query params.
                .andExpect(jsonPath("$.paths['/api/deputados'].get.parameters[*].name").value(hasItem("partido")))
                // Only what a visitor can use: no /admin, no /interno and no internal client attribute.
                .andExpect(jsonPath("$.paths['/admin/cargas']").doesNotExist())
                .andExpect(jsonPath("$.paths['/admin/cargas/cadastros']").doesNotExist())
                .andExpect(jsonPath("$.paths['/interno/visitas']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/proposicoes/{id}'].get.parameters[*].name").value(not(hasItem("cliente"))))
                // Only the personal API key (optional), never the /admin or /interno credential.
                .andExpect(jsonPath("$.components.securitySchemes.length()").value(1))
                .andExpect(jsonPath("$.components.securitySchemes.chaveApi.name").value("X-Nexo-Chave"))
                .andExpect(jsonPath("$.security").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void publicHealth() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
