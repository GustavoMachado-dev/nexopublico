package br.dev.gfmachado.nexopublico.compatibility;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MvcResult;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wire-level guards for identifier translation, using only the existing fictitious local dataset. */
class HttpContractCompatibilityTest extends IntegrationTest {

    @Test
    void filteredDeputyPageKeepsPortugueseJsonNamesAndNumericValues() throws Exception {
        MvcResult result = mvc.perform(get("/api/deputados")
                        .param("nome", "JOAO acao").param("legislatura", "57")
                        .param("pagina", "1").param("itens", "2"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().json(fixture("filtered-deputy-page.json")))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].gastoMensal.valores", hasSize(12)))
                .andReturn();

        assertObjectKeys(result, "$", "page");
        assertObjectKeys(result, "$.itens[0]", "deputyListItem");
        assertObjectKeys(result, "$.itens[0].metricas", "metrics");
        assertObjectKeys(result, "$.itens[0].metricas.presencaVotacoes", "indicator");
        assertObjectKeys(result, "$.itens[0].gastoMensal", "monthlySpending");
    }

    @Test
    void defaultPaginationAndSortDirectionRemainStable() throws Exception {
        mvc.perform(get("/api/deputados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.itensPorPagina").value(20))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.itens[*].id").value(contains(10004, 10003, 10001, 10002, 10005)));

        mvc.perform(get("/api/deputados").param("ordenarPor", "gasto"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].id").value(10001));

        mvc.perform(get("/api/deputados").param("ordenarPor", "nome").param("ordem", "desc")
                        .param("pagina", "2").param("itens", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(2))
                .andExpect(jsonPath("$.itensPorPagina").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.itens[*].id").value(contains(10001, 10003)));
    }

    @Test
    void individualMethodParametersKeepTheirPublishedNames() throws Exception {
        mvc.perform(get("/api/deputados/distribuicao").param("legislatura", "56"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legislatura").value(56));

        mvc.perform(get("/api/deputados/10001/semelhantes").param("legislatura", "57")
                        .param("limite", "1").param("maisDiferentes", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deputado.id").value(10003))
                .andExpect(jsonPath("$[0].concordancia").value(0.0));
    }

    @Test
    void recordAndMethodValidationExposeOriginalFieldNames() throws Exception {
        mvc.perform(get("/api/deputados").param("itens", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erros[0].campo").value("itens"))
                .andExpect(jsonPath("$.erros[0].mensagem").isString());

        mvc.perform(get("/api/deputados/distribuicao").param("legislatura", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("legislatura"));

        mvc.perform(get("/api/deputados/comparar").param("ids", "10001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("ids"));
    }

    @Test
    void invalidRecordBindingKeepsProblemDetailsAndPortugueseErrorKeys() throws Exception {
        mvc.perform(get("/api/deputados/10001/gastos").param("ano", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(content().json(fixture("invalid-year.json")));
    }

    @Test
    void spendingResponseKeepsAmountsAndNestedTransportNames() throws Exception {
        MvcResult result = mvc.perform(get("/api/deputados/10001/gastos").param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(content().json(fixture("deputy-spending.json")))
                .andExpect(jsonPath("$.porMes", hasSize(12)))
                .andExpect(jsonPath("$.porMes[0].mes").value(1))
                .andExpect(jsonPath("$.porMes[11].mes").value(12))
                .andReturn();

        assertObjectKeys(result, "$", "spending");
        assertObjectKeys(result, "$.deputado", "deputyReference");
        assertObjectKeys(result, "$.periodo", "period");
        assertObjectKeys(result, "$.resumo", "spendingSummary");
        assertObjectKeys(result, "$.lancamentos", "page");
        assertObjectKeys(result, "$.lancamentos.itens[0]", "expense");
    }

    @Test
    void missingResourceKeepsPortugueseResourceCodeAndProblemStatus() throws Exception {
        mvc.perform(get("/api/deputados/99999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(header().string("Cache-Control", "no-store"))
                // RFC 9457: an absent "type" means "about:blank"; the API has never sent the field.
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.recurso").value("deputado"))
                .andExpect(jsonPath("$.id").value(99999));
    }

    @Test
    void votingFilterCodesAndOriginalVoteLabelsRemainCompatible() throws Exception {
        mvc.perform(get("/api/votacoes").param("dataInicio", "2024-01-01")
                        .param("dataFim", "2024-12-31").param("resultado", "aprovada"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens").isNotEmpty())
                .andExpect(jsonPath("$.itens[*].resultado").value(everyItem(is("APROVADA"))));

        mvc.perform(get("/api/deputados/10002/votacoes").param("ano", "2024")
                        .param("divergencias", "true").param("itens", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(7))
                .andExpect(jsonPath("$.itens[*].voto").value(everyItem(is("Não"))))
                .andExpect(jsonPath("$.itens[*].orientacaoPartido").value(everyItem(is("Sim"))));
    }

    @Test
    void internalSessionBodyAndAuthenticationRemainCompatible() throws Exception {
        mvc.perform(post("/interno/conta/sessao").contentType("application/json")
                        .content("{\"sessao\":\"compatibility-unknown-session\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/interno/conta/sessao").with(httpBasic("frontend", "teste-interno"))
                        .contentType("application/json").content("{\"session\":\"compatibility-unknown-session\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("sessao"));

        mvc.perform(post("/interno/conta/sessao").with(httpBasic("frontend", "teste-interno"))
                        .contentType("application/json").content("{\"sessao\":\"compatibility-unknown-session\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    private static void assertObjectKeys(MvcResult result, String path, String shape) throws Exception {
        Properties expected = new Properties();
        try (InputStream input = new ClassPathResource("compatibility/http/transport-shapes.properties").getInputStream()) {
            expected.load(input);
        }
        String keys = expected.getProperty(shape);
        assertThat(keys).as("Frozen transport shape %s", shape).isNotNull();
        Map<?, ?> object = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
        assertThat(object.keySet().stream().map(String::valueOf).toList())
                .as("Published JSON keys at %s", path)
                .containsExactlyInAnyOrder(keys.split(","));
    }

    private static String fixture(String name) throws Exception {
        try (InputStream input = new ClassPathResource("compatibility/http/" + name).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
