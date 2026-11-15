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
    ApiKeyUsageCounter contador;

    @Test
    void contaRequisicoesPorChaveESomaNaConta() throws Exception {
        String sessao = novaConta();
        String corpo = conta("/chaves/criar", Map.of("sessao", sessao, "nome", "Script"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(corpo, "$.id")).longValue();

        // Sem uso ainda: a chave aparece com total zero.
        conta("/uso", Map.of("sessao", sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias").value(30))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].id").value((int) id))
                .andExpect(jsonPath("$.chaves[0].total").value(0))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(0));

        // Três requisições registradas em memória e descarregadas em lote.
        contador.registrar(id);
        contador.registrar(id);
        contador.registrar(id);
        contador.descarregar();

        conta("/uso", Map.of("sessao", sessao))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.chaves[0].total").value(3))
                .andExpect(jsonPath("$.chaves[0].serie.length()").value(1))
                .andExpect(jsonPath("$.chaves[0].serie[0].requisicoes").value(3));

        // NewEntry descarga soma ao total do mesmo dia (upsert), não substitui.
        contador.registrar(id);
        contador.descarregar();
        conta("/uso", Map.of("sessao", sessao)).andExpect(jsonPath("$.total").value(4));
    }

    @Test
    void usoDeUmaContaNaoVazaParaOutra() throws Exception {
        String sessaoA = novaConta();
        long idA = ((Number) JsonPath.read(conta("/chaves/criar", Map.of("sessao", sessaoA, "nome", "A"))
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        contador.registrar(idA);
        contador.descarregar();

        // Outra conta não vê o uso da primeira.
        String sessaoB = novaConta();
        conta("/chaves/criar", Map.of("sessao", sessaoB, "nome", "B")).andExpect(status().isOk());
        conta("/uso", Map.of("sessao", sessaoB))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.chaves[0].total").value(0));
    }
}
