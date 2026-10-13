package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api só leitura e público; /admin com HTTP Basic (senha "teste" no perfil de teste). */
class SegurancaIntegracaoTest extends IntegracaoTest {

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
    void documentacaoOpenApiPublica() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("NexoPúblico API"))
                // Os records de parâmetros (@ParameterObject) aparecem como query params separados.
                .andExpect(jsonPath("$.paths['/api/deputados'].get.parameters[*].name").value(hasItem("partido")))
                .andExpect(jsonPath("$.paths['/admin/cargas'].get.security[0].admin").exists());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void healthPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
