package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api só leitura e público; /admin com HTTP Basic (senha "teste" no perfil de teste). */
class SecurityIntegrationTest extends IntegrationTest {

    @Test
    void apiPublicaSoAceitaLeitura() throws Exception {
        mvc.perform(get("/api/sobre/dados")).andExpect(status().isOk());
        mvc.perform(post("/api/deputados")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminExigeCredencial() throws Exception {
        mvc.perform(get("/admin/cargas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas").with(httpBasic("admin", "errada"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].recurso").value(hasItem("despesas")));
    }

    @Test
    void adminDisparaCarga() throws Exception {
        // Recalcular os resumos com os mesmos dados não muda a base dos outros testes.
        mvc.perform(post("/admin/cargas/resumos/{ano}", ANO).with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CONCLUIDA"));
    }

    @Test
    void filaExigeCredencial() throws Exception {
        mvc.perform(get("/admin/cargas/fila")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendentes").isArray())
                .andExpect(jsonPath("$.concluidas").isArray());
    }

    @Test
    void enfileiraEExecutaCargaComEtapas() throws Exception {
        // 202 ao enfileirar; a recarga de resumos roda na fila e não muda a base dos outros testes.
        mvc.perform(post("/admin/cargas/fila")
                        .param("tipo", "resumos").param("valor", String.valueOf(ANO))
                        .with(httpBasic("admin", "teste")))
                .andExpect(status().isAccepted());

        aguardarFilaOciosa();
        mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executando").doesNotExist())
                .andExpect(jsonPath("$.concluidas[0].tipo").value("resumos"))
                .andExpect(jsonPath("$.concluidas[0].situacao").value("CONCLUIDA"))
                .andExpect(jsonPath("$.concluidas[0].etapas[0].situacao").value("CONCLUIDA"));
    }

    @Test
    void enfileirarTipoInvalidoRecusa() throws Exception {
        mvc.perform(post("/admin/cargas/fila")
                        .param("tipo", "xpto").param("valor", "2024")
                        .with(httpBasic("admin", "teste")))
                .andExpect(status().isBadRequest());
    }

    /** Espera a fila (executor de uma thread) voltar ao ocioso: sem tarefa em execução. */
    private void aguardarFilaOciosa() throws Exception {
        for (int i = 0; i < 100; i++) {
            String corpo = mvc.perform(get("/admin/cargas/fila").with(httpBasic("admin", "teste")))
                    .andReturn().getResponse().getContentAsString();
            if (corpo.contains("\"executando\":null") && corpo.contains("\"concluidas\":[{")) return;
            Thread.sleep(100);
        }
        throw new AssertionError("A fila não terminou a tarefa a tempo");
    }

    @Test
    void documentacaoOpenApiPublica() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("NexoPúblico API"))
                // Os records de parâmetros (@ParameterObject) aparecem como query params separados.
                .andExpect(jsonPath("$.paths['/api/deputados'].get.parameters[*].name").value(hasItem("partido")))
                // Só o que um visitante pode usar: sem /admin, sem /interno e sem o atributo interno do cliente.
                .andExpect(jsonPath("$.paths['/admin/cargas']").doesNotExist())
                .andExpect(jsonPath("$.paths['/admin/cargas/cadastros']").doesNotExist())
                .andExpect(jsonPath("$.paths['/interno/visitas']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/proposicoes/{id}'].get.parameters[*].name").value(not(hasItem("cliente"))))
                // Só a chave de API pessoal (opcional), nunca a credencial de /admin ou /interno.
                .andExpect(jsonPath("$.components.securitySchemes.length()").value(1))
                .andExpect(jsonPath("$.components.securitySchemes.chaveApi.name").value("X-Nexo-Chave"))
                .andExpect(jsonPath("$.security").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void healthPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
