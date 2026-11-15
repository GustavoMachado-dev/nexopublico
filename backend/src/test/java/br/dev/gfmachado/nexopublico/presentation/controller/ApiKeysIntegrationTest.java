package br.dev.gfmachado.nexopublico.presentation.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chaves de API pessoais (C3): criar (mostrada uma vez), listar sem o segredo, teto de 3, revogar, exportar. */
class ApiKeysIntegrationTest extends AccountIntegrationTest {

    @Test
    void createListRevoke() throws Exception {
        String session = newAccount();
        String body = account("/chaves/criar", Map.of("sessao", session, "nome", "Script de pesquisa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chave").value(org.hamcrest.Matchers.matchesPattern("nx_[A-Za-z0-9_-]{43}")))
                .andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(body, "$.chave");
        int id = JsonPath.read(body, "$.id");

        account("/chaves", Map.of("sessao", session))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Script de pesquisa"))
                .andExpect(jsonPath("$[0].prefixo").value(key.substring(0, 11)))
                .andExpect(jsonPath("$[0].chave").doesNotExist());
        account("/exportar", Map.of("sessao", session)).andExpect(jsonPath("$.chaves[0].prefixo").value(key.substring(0, 11)));
        // O banco guarda só o hash.
        org.assertj.core.api.Assertions.assertThat(jdbc.sql("SELECT count(*) FROM conta.chave_api WHERE prefixo = :p AND hash IS NOT NULL")
                .param("p", key.substring(0, 11)).query(Integer.class).single()).isEqualTo(1);

        account("/chaves/criar", Map.of("sessao", session)).andExpect(status().isOk());
        account("/chaves/criar", Map.of("sessao", session)).andExpect(status().isOk());
        account("/chaves/criar", Map.of("sessao", session)).andExpect(status().isBadRequest());

        String other = newAccount();
        account("/chaves/revogar", Map.of("sessao", other, "id", id)).andExpect(status().isNotFound());
        account("/chaves/revogar", Map.of("sessao", session, "id", id)).andExpect(status().isNoContent());
        account("/chaves", Map.of("sessao", session)).andExpect(jsonPath("$.length()").value(2));
        account("/chaves/criar", Map.of("sessao", session)).andExpect(status().isOk());
    }

    @Test
    void usageMetricsOnlyWithFiveAccountsOrMore() throws Exception {
        for (int i = 0; i < 5; i++) {
            String session = newAccount();
            account("/chaves/criar", Map.of("sessao", session)).andExpect(status().isOk());
        }
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/sobre/publico"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        java.util.List<Integer> keys = JsonPath.read(body, "$.uso[?(@.acao == 'CHAVES')].contas");
        org.assertj.core.api.Assertions.assertThat(keys).singleElement().satisfies(n -> org.assertj.core.api.Assertions.assertThat(n).isGreaterThanOrEqualTo(5));
        java.util.List<String> actions = JsonPath.read(body, "$.uso[*].acao");
        org.assertj.core.api.Assertions.assertThat(actions).containsExactly("ALERTAS", "RELATORIOS", "CHAVES");
        // Todas as contas de teste são de PE: o grupo aparece com o total da funcionalidade.
        java.util.List<Integer> pe = JsonPath.read(body, "$.uso[?(@.acao == 'CHAVES')].porUf[?(@.grupo == 'PE')].contas");
        org.assertj.core.api.Assertions.assertThat(pe).containsExactly(keys.get(0));
    }
}
