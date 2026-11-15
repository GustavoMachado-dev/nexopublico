package br.dev.gfmachado.nexopublico.presentation.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Relatórios com IA salvos na conta (C4): salvar, listar, abrir só os da própria conta, excluir, exportar. */
class ReportsIntegrationTest extends AccountIntegrationTest {

    @Test
    void saveListOpenAndDeleteOnlyInOwnAccount() throws Exception {
        String session = newAccount();
        String body = account("/relatorios/salvar", report(session, "## Gastos\n\nTexto \"gerado\"."))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(body, "$.id");

        account("/relatorios", Map.of("sessao", session))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Compare os gastos"))
                .andExpect(jsonPath("$[0].modelo").value("claude-opus-5-5"));
        account("/relatorios/abrir", Map.of("sessao", session, "id", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto").value("## Gastos\n\nTexto \"gerado\"."))
                .andExpect(jsonPath("$.recortes[0].fonte").value("/api/deputados/10001"))
                .andExpect(jsonPath("$.uso.input_tokens").value(1200));
        account("/exportar", Map.of("sessao", session)).andExpect(jsonPath("$.relatorios[0].pedido").value("Compare os gastos"));

        String other = newAccount();
        account("/relatorios/abrir", Map.of("sessao", other, "id", id)).andExpect(status().isNotFound());
        account("/relatorios/excluir", Map.of("sessao", other, "id", id)).andExpect(status().isNotFound());

        account("/relatorios/excluir", Map.of("sessao", session, "id", id)).andExpect(status().isNoContent());
        account("/relatorios", Map.of("sessao", session)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsEmptyTextAndOriginOutsideApi() throws Exception {
        String session = newAccount();
        account("/relatorios/salvar", report(session, "  ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("texto"));
        var body = new LinkedHashMap<>(report(session, "texto"));
        body.put("recortes", List.of(Map.of("fonte", "https://outro.site/x", "carga", "2026-10-21")));
        account("/relatorios/salvar", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("recortes"));
    }

    @Test
    void acceptsOtherProviderModelWithoutEffort() throws Exception {
        String session = newAccount();
        var body = new LinkedHashMap<>(report(session, "texto"));
        body.put("modelo", "openrouter:meta-llama/Llama-3.3-70B-Instruct");
        body.remove("esforco");
        account("/relatorios/salvar", body).andExpect(status().isOk());
        account("/relatorios", Map.of("sessao", session)).andExpect(jsonPath("$[0].modelo").value("openrouter:meta-llama/Llama-3.3-70B-Instruct"));

        body.put("modelo", "modelo com espaço");
        account("/relatorios/salvar", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("modelo"));
    }

    private static Map<String, Object> report(String session, String text) {
        var r = new LinkedHashMap<String, Object>();
        r.put("sessao", session);
        r.put("pedido", "Compare os gastos");
        r.put("recortes", List.of(Map.of("fonte", "/api/deputados/10001", "carga", "2026-10-21")));
        r.put("modelo", "claude-opus-5-5");
        r.put("esforco", "medium");
        r.put("versaoSistema", "2026-10-22");
        r.put("texto", text);
        r.put("uso", Map.of("input_tokens", 1200, "output_tokens", 800));
        return r;
    }
}
