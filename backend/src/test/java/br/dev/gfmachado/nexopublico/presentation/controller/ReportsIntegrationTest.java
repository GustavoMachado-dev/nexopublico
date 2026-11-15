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
    void salvarListarAbrirEExcluirSoNaPropriaConta() throws Exception {
        String sessao = novaConta();
        String corpo = conta("/relatorios/salvar", relatorio(sessao, "## Gastos\n\nTexto \"gerado\"."))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(corpo, "$.id");

        conta("/relatorios", Map.of("sessao", sessao))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Compare os gastos"))
                .andExpect(jsonPath("$[0].modelo").value("claude-opus-5-5"));
        conta("/relatorios/abrir", Map.of("sessao", sessao, "id", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto").value("## Gastos\n\nTexto \"gerado\"."))
                .andExpect(jsonPath("$.recortes[0].fonte").value("/api/deputados/10001"))
                .andExpect(jsonPath("$.uso.input_tokens").value(1200));
        conta("/exportar", Map.of("sessao", sessao)).andExpect(jsonPath("$.relatorios[0].pedido").value("Compare os gastos"));

        String outra = novaConta();
        conta("/relatorios/abrir", Map.of("sessao", outra, "id", id)).andExpect(status().isNotFound());
        conta("/relatorios/excluir", Map.of("sessao", outra, "id", id)).andExpect(status().isNotFound());

        conta("/relatorios/excluir", Map.of("sessao", sessao, "id", id)).andExpect(status().isNoContent());
        conta("/relatorios", Map.of("sessao", sessao)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void recusaTextoVazioEOrigemForaDaApi() throws Exception {
        String sessao = novaConta();
        conta("/relatorios/salvar", relatorio(sessao, "  ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("texto"));
        var corpo = new LinkedHashMap<>(relatorio(sessao, "texto"));
        corpo.put("recortes", List.of(Map.of("fonte", "https://outro.site/x", "carga", "2026-10-21")));
        conta("/relatorios/salvar", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("recortes"));
    }

    @Test
    void aceitaModeloDeOutroProvedorSemEsforco() throws Exception {
        String sessao = novaConta();
        var corpo = new LinkedHashMap<>(relatorio(sessao, "texto"));
        corpo.put("modelo", "openrouter:meta-llama/Llama-3.3-70B-Instruct");
        corpo.remove("esforco");
        conta("/relatorios/salvar", corpo).andExpect(status().isOk());
        conta("/relatorios", Map.of("sessao", sessao)).andExpect(jsonPath("$[0].modelo").value("openrouter:meta-llama/Llama-3.3-70B-Instruct"));

        corpo.put("modelo", "modelo com espaço");
        conta("/relatorios/salvar", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("modelo"));
    }

    private static Map<String, Object> relatorio(String sessao, String texto) {
        var r = new LinkedHashMap<String, Object>();
        r.put("sessao", sessao);
        r.put("pedido", "Compare os gastos");
        r.put("recortes", List.of(Map.of("fonte", "/api/deputados/10001", "carga", "2026-10-21")));
        r.put("modelo", "claude-opus-5-5");
        r.put("esforco", "medium");
        r.put("versaoSistema", "2026-10-22");
        r.put("texto", texto);
        r.put("uso", Map.of("input_tokens", 1200, "output_tokens", 800));
        return r;
    }
}
