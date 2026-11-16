package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ApiKeyUsageCounter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Usage dashboard: ApiKeyUsageCounter counts requests per key, flushes them in batches (upsert) and /uso sums them
 * per account.
 */
class ApiKeyUsageIntegrationTest extends AccountIntegrationTest {

    @Autowired
    ApiKeyUsageCounter counter;

    @Test
    void countsRequestsPerKeyAndAddsToAccount() throws Exception {
        String session = newAccount();
        String body = account("/chaves/criar", Map.of("sessao", session, "nome", "Script"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        // No usage yet: the key shows up with a total of zero.
        account("/uso", Map.of("sessao", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias").value(30))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].id").value((int) id))
                .andExpect(jsonPath("$.chaves[0].total").value(0))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(0));

        // Three requests recorded in memory and flushed in a batch.
        counter.register(id);
        counter.register(id);
        counter.register(id);
        counter.flush();

        account("/uso", Map.of("sessao", session))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.chaves[0].total").value(3))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].serie[0].requisicoes").value(3));

        // A new flush adds to the same day's total (upsert) instead of replacing it.
        counter.register(id);
        counter.flush();
        account("/uso", Map.of("sessao", session)).andExpect(jsonPath("$.total").value(4));
    }

    @Test
    void oneAccountUsageDoesNotLeakToAnother() throws Exception {
        String sessionA = newAccount();
        long idA = ((Number) JsonPath.read(account("/chaves/criar", Map.of("sessao", sessionA, "nome", "A"))
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        counter.register(idA);
        counter.flush();

        // Another account does not see the first one's usage.
        String sessionB = newAccount();
        account("/chaves/criar", Map.of("sessao", sessionB, "nome", "B")).andExpect(status().isOk());
        account("/uso", Map.of("sessao", sessionB))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves[0].total").value(0));
    }
}
