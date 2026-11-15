package br.dev.gfmachado.nexopublico.presentation.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chaves de API pessoais (C3): criar (mostrada uma vez), listar sem o segredo, teto de 3, revogar, exportar. */
class ApiKeysIntegrationTest extends AccountIntegrationTest {

    @Test
    void criarListarRevogar() throws Exception {
        String sessao = novaConta();
        String corpo = conta("/chaves/criar", Map.of("sessao", sessao, "nome", "Script de pesquisa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chave").value(org.hamcrest.Matchers.matchesPattern("nx_[A-Za-z0-9_-]{43}")))
                .andReturn().getResponse().getContentAsString();
        String chave = JsonPath.read(corpo, "$.chave");
        int id = JsonPath.read(corpo, "$.id");

        conta("/chaves", Map.of("sessao", sessao))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Script de pesquisa"))
                .andExpect(jsonPath("$[0].prefixo").value(chave.substring(0, 11)))
                .andExpect(jsonPath("$[0].chave").doesNotExist());
        conta("/exportar", Map.of("sessao", sessao)).andExpect(jsonPath("$.chaves[0].prefixo").value(chave.substring(0, 11)));
        // O banco guarda só o hash.
        org.assertj.core.api.Assertions.assertThat(jdbc.sql("SELECT count(*) FROM conta.chave_api WHERE prefixo = :p AND hash IS NOT NULL")
                .param("p", chave.substring(0, 11)).query(Integer.class).single()).isEqualTo(1);

        conta("/chaves/criar", Map.of("sessao", sessao)).andExpect(status().isOk());
        conta("/chaves/criar", Map.of("sessao", sessao)).andExpect(status().isOk());
        conta("/chaves/criar", Map.of("sessao", sessao)).andExpect(status().isBadRequest());

        String outra = novaConta();
        conta("/chaves/revogar", Map.of("sessao", outra, "id", id)).andExpect(status().isNotFound());
        conta("/chaves/revogar", Map.of("sessao", sessao, "id", id)).andExpect(status().isNoContent());
        conta("/chaves", Map.of("sessao", sessao)).andExpect(jsonPath("$.length()").value(2));
        conta("/chaves/criar", Map.of("sessao", sessao)).andExpect(status().isOk());
    }

    @Test
    void metricasDeUsoSoComCincoContasOuMais() throws Exception {
        for (int i = 0; i < 5; i++) {
            String sessao = novaConta();
            conta("/chaves/criar", Map.of("sessao", sessao)).andExpect(status().isOk());
        }
        String corpo = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/sobre/publico"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        java.util.List<Integer> chaves = JsonPath.read(corpo, "$.uso[?(@.acao == 'CHAVES')].contas");
        org.assertj.core.api.Assertions.assertThat(chaves).singleElement().satisfies(n -> org.assertj.core.api.Assertions.assertThat(n).isGreaterThanOrEqualTo(5));
        java.util.List<String> acoes = JsonPath.read(corpo, "$.uso[*].acao");
        org.assertj.core.api.Assertions.assertThat(acoes).containsExactly("ALERTAS", "RELATORIOS", "CHAVES");
        // Todas as contas de teste são de PE: o grupo aparece com o total da funcionalidade.
        java.util.List<Integer> pe = JsonPath.read(corpo, "$.uso[?(@.acao == 'CHAVES')].porUf[?(@.grupo == 'PE')].contas");
        org.assertj.core.api.Assertions.assertThat(pe).containsExactly(chaves.get(0));
    }
}
