package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ApiKeyUsageCounter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Painel de uso: ApiKeyUsageCounter conta as requisições por chave, descarrega em lote (upsert) e o /uso soma por conta. */
class ApiKeyUsageIntegrationTest extends AccountIntegrationTest {

    @Autowired
    ApiKeyUsageCounter counter;

    @Test
    void countsRequestsPerKeyAndAddsToAccount() throws Exception {
        String session = newAccount();
        String body = account("/chaves/criar", Map.of("sessao", session, "nome", "Script"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        // Sem uso ainda: a chave aparece com total zero.
        account("/uso", Map.of("sessao", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias").value(30))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].id").value((int) id))
                .andExpect(jsonPath("$.chaves[0].total").value(0))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(0));

        // Três requisições registradas em memória e descarregadas em lote.
        counter.register(id);
        counter.register(id);
        counter.register(id);
        counter.flush();

        account("/uso", Map.of("sessao", session))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.chaves[0].total").value(3))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].serie[0].requisicoes").value(3));

        // NewEntry descarga soma ao total do mesmo dia (upsert), não substitui.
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

        // Outra conta não vê o uso da primeira.
        String sessionB = newAccount();
        account("/chaves/criar", Map.of("sessao", sessionB, "nome", "B")).andExpect(status().isOk());
        account("/uso", Map.of("sessao", sessionB))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves[0].total").value(0));
    }
}
