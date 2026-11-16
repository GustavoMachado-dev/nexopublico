package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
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
 * Outlier lab against the test dataset: 15 expense entries in 2 categories, below the minimum of 30 per group.
 * The detection itself is covered by OutlierDetectionTest; here, the API contract and the refusal to evaluate
 * small samples.
 */
class OutliersIntegrationTest extends IntegrationTest {

    @Autowired CacheManager caches;

    @Test
    void categoriesWithFewEntriesAreNotEvaluated() throws Exception {
        mvc.perform(get("/api/analises/outliers").param("ano", String.valueOf(YEAR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criterio.metodo").value("MAD"))
                .andExpect(jsonPath("$.criterio.parametro").value(3.5))
                .andExpect(jsonPath("$.lancamentos").value(15))
                .andExpect(jsonPath("$.avaliados").value(0))
                .andExpect(jsonPath("$.categorias", hasSize(2)))
                .andExpect(jsonPath("$.categorias[*].observacao", everyItem(is("AMOSTRA_PEQUENA"))))
                .andExpect(jsonPath("$.histograma").isEmpty());

        mvc.perform(get("/api/analises/outliers/lancamentos").param("ano", String.valueOf(YEAR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void chosenCategoryIncludesHistogram() throws Exception {
        String category = jdbc.sql("SELECT min(tipo_despesa_id)::text FROM core.despesa WHERE ano = :ano")
                .param("ano", YEAR).query(String.class).single();
        mvc.perform(get("/api/analises/outliers").param("ano", String.valueOf(YEAR)).param("categoria", category)
                        .param("metodo", "iqr").param("escala", "log"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criterio.metodo").value("IQR"))
                .andExpect(jsonPath("$.criterio.parametro").value(1.5))
                .andExpect(jsonPath("$.criterio.escala").value("LOG"))
                .andExpect(jsonPath("$.histograma").isNotEmpty());
    }

    @Test
    void parameterOutsideMethodListIsRejected() throws Exception {
        mvc.perform(get("/api/analises/outliers").param("metodo", "IQR").param("parametro", "3.5"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/analises/outliers").param("metodo", "media"))
                .andExpect(status().isBadRequest());
    }

    /** The list had no cache: every page visit took one of the HeavyQueries slots. */
    @Test
    void entriesAreCachedWithBoundedKeys() throws Exception {
        var nativeCache = ((CaffeineCache) caches.getCache("lancamentos-incomuns")).getNativeCache();
        nativeCache.invalidateAll();
        String route = "/api/analises/outliers/lancamentos";
        mvc.perform(get(route).param("ano", String.valueOf(YEAR))).andExpect(status().isOk());
        mvc.perform(get(route).param("ano", String.valueOf(YEAR))).andExpect(status().isOk());
        // A category outside the reference list becomes "no category", as in /outliers: same key.
        mvc.perform(get(route).param("ano", String.valueOf(YEAR)).param("categoria", "999999")).andExpect(status().isOk());
        nativeCache.cleanUp();
        assertThat(nativeCache.estimatedSize()).isEqualTo(1);

        mvc.perform(get(route).param("pagina", "2001")).andExpect(status().isBadRequest());
    }
}
