package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Índice das páginas de detalhe para o sitemap: só com a credencial interna. */
class IndexIntegrationTest extends IntegrationTest {

    @Test
    void resumoTemOsSeteTipos() throws Exception {
        long deputadosComResumo = jdbc.sql("SELECT count(DISTINCT deputado_id) FROM leitura.resumo_deputado").query(Long.class).single();
        mvc.perform(get("/interno/indice").with(httpBasic("frontend", "teste-interno")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itensPorPagina").value(10_000))
                .andExpect(jsonPath("$.tipos", hasSize(7)))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'deputados')].total").value(contains((int) deputadosComResumo)))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'votacoes')].total").value(contains(36)));
    }

    @Test
    void paginaTrazIdsDaUrlComDataDaCarga() throws Exception {
        mvc.perform(get("/interno/indice/votacoes").with(httpBasic("frontend", "teste-interno")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("votacoes"))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.itens", hasSize(36)))
                .andExpect(jsonPath("$.itens[0].atualizadoEm", notNullValue()));
        mvc.perform(get("/interno/indice/votacoes?pagina=2").with(httpBasic("frontend", "teste-interno")))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    @Test
    void fornecedoresSoComCnpj() throws Exception {
        String corpo = mvc.perform(get("/interno/indice/fornecedores").with(httpBasic("frontend", "teste-interno")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()", greaterThan(0)))
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(corpo, "$.itens[*].id");
        List<String> documentos = jdbc.sql("SELECT cnpj_cpf FROM core.fornecedor WHERE id = ANY(:ids)")
                .param("ids", ids.stream().map(Integer::valueOf).toArray(Integer[]::new)).query(String.class).list();
        assertThat(documentos).allMatch(d -> d.length() == 14);
    }

    @Test
    void tipoDesconhecidoEPaginaInvalida() throws Exception {
        mvc.perform(get("/interno/indice/inventado").with(httpBasic("frontend", "teste-interno"))).andExpect(status().isNotFound());
        mvc.perform(get("/interno/indice/deputados?pagina=0").with(httpBasic("frontend", "teste-interno"))).andExpect(status().isBadRequest());
    }

    @Test
    void exigeACredencialInterna() throws Exception {
        mvc.perform(get("/interno/indice")).andExpect(status().isUnauthorized());
        mvc.perform(get("/interno/indice").with(httpBasic("admin", "teste"))).andExpect(status().isForbidden());
    }
}
