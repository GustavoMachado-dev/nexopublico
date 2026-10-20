package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Laboratório de outliers contra a base de teste: 15 lançamentos em 2 categorias, abaixo do mínimo de 30 por
 * grupo. A detecção em si é coberta por DeteccaoOutliersTest; aqui, o contrato da API e a recusa de avaliar
 * amostras pequenas.
 */
class OutliersIntegracaoTest extends IntegracaoTest {

    @Autowired CacheManager caches;

    @Test
    void categoriasComPoucosLancamentosNaoSaoAvaliadas() throws Exception {
        mvc.perform(get("/api/analises/outliers").param("ano", String.valueOf(ANO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criterio.metodo").value("MAD"))
                .andExpect(jsonPath("$.criterio.parametro").value(3.5))
                .andExpect(jsonPath("$.lancamentos").value(15))
                .andExpect(jsonPath("$.avaliados").value(0))
                .andExpect(jsonPath("$.categorias", hasSize(2)))
                .andExpect(jsonPath("$.categorias[*].observacao", everyItem(is("AMOSTRA_PEQUENA"))))
                .andExpect(jsonPath("$.histograma").isEmpty());

        mvc.perform(get("/api/analises/outliers/lancamentos").param("ano", String.valueOf(ANO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void categoriaEscolhidaTrazHistograma() throws Exception {
        String categoria = jdbc.sql("SELECT min(tipo_despesa_id)::text FROM core.despesa WHERE ano = :ano")
                .param("ano", ANO).query(String.class).single();
        mvc.perform(get("/api/analises/outliers").param("ano", String.valueOf(ANO)).param("categoria", categoria)
                        .param("metodo", "iqr").param("escala", "log"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criterio.metodo").value("IQR"))
                .andExpect(jsonPath("$.criterio.parametro").value(1.5))
                .andExpect(jsonPath("$.criterio.escala").value("LOG"))
                .andExpect(jsonPath("$.histograma").isNotEmpty());
    }

    @Test
    void parametroForaDaListaDoMetodoEhRecusado() throws Exception {
        mvc.perform(get("/api/analises/outliers").param("metodo", "IQR").param("parametro", "3.5"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/outliers").param("metodo", "media"))
                .andExpect(status().isBadRequest());
    }

    /** A lista não tinha cache: cada visita à página ocupava uma das vagas de ConsultasPesadas. */
    @Test
    void lancamentosFicamEmCacheComChavesLimitadas() throws Exception {
        var nativo = ((CaffeineCache) caches.getCache("lancamentos-incomuns")).getNativeCache();
        nativo.invalidateAll();
        String rota = "/api/analises/outliers/lancamentos";
        mvc.perform(get(rota).param("ano", String.valueOf(ANO))).andExpect(status().isOk());
        mvc.perform(get(rota).param("ano", String.valueOf(ANO))).andExpect(status().isOk());
        // Categoria fora da lista de referência vira "sem categoria", como em /outliers: mesma chave.
        mvc.perform(get(rota).param("ano", String.valueOf(ANO)).param("categoria", "999999")).andExpect(status().isOk());
        nativo.cleanUp();
        assertThat(nativo.estimatedSize()).isEqualTo(1);

        mvc.perform(get(rota).param("pagina", "2001")).andExpect(status().isBadRequest());
    }
}
