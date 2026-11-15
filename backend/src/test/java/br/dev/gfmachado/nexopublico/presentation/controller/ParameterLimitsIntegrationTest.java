package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pairâmetros que entram nas chaves dos caches têm faixa fechada: fora dela, 400 em vez de uma entrada nova
 * no cache (ver CacheConfig).
 */
class ParameterLimitsIntegrationTest extends IntegrationTest {

    @Test
    void parametrosForaDaFaixaDao400() throws Exception {
        mvc.perform(get("/api/analises/proximidade").param("legislatura", "100")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/partidos").param("legislatura", "100")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/frentes").param("minimoMembros", "514")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/gargalos").param("minimoPassagens", "1001")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/gargalos").param("tipo", "PL", "x".repeat(11))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/gargalos").param("tipo", "P L")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/fornecedores").param("pagina", "2001")).andExpect(status().isBadRequest());
    }

    @Test
    void parametrosNaFaixaContinuamAceitos() throws Exception {
        mvc.perform(get("/api/analises/frentes").param("minimoMembros", "513")).andExpect(status().isOk());
        mvc.perform(get("/api/analises/gargalos").param("minimoPassagens", "1000").param("tipo", "PL", "PEC"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/fornecedores").param("pagina", "2000")).andExpect(status().isOk());
        mvc.perform(get("/api/fornecedores").param("busca", "a%_")).andExpect(status().isOk());
    }

    @Test
    void categoriaDesconhecidaNoLaboratorioViraNula() throws Exception {
        mvc.perform(get("/api/analises/outliers").param("ano", String.valueOf(ANO)).param("categoria", "987654"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoria").doesNotExist())
                .andExpect(jsonPath("$.histograma").isEmpty());
    }
}
