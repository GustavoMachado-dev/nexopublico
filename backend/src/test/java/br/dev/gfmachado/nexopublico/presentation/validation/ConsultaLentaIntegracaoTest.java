package br.dev.gfmachado.nexopublico.presentation.validation;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consulta que passa do timeout: os services de leitura têm @Transactional(timeout = ...); o driver cancela o
 * comando no Postgres e a API responde 503 em vez de 500.
 */
class ConsultaLentaIntegracaoTest extends IntegracaoTest {

    @Autowired PlatformTransactionManager transacoes;

    @Test
    void timeoutDaTransacaoCancelaOComandoNoBanco() {
        TransactionTemplate leitura = new TransactionTemplate(transacoes);
        leitura.setReadOnly(true);
        leitura.setTimeout(1);

        assertThatThrownBy(() -> leitura.executeWithoutResult(
                s -> jdbc.sql("SELECT pg_sleep(5)").query().singleValue()))
                .isInstanceOf(QueryTimeoutException.class);
    }

    @Test
    void timeoutViraRespostaDe503() throws Exception {
        MockMvc api = MockMvcBuilders.standaloneSetup(new ConsultaQueEstoura())
                .setControllerAdvice(new TratamentoErros()).build();

        api.perform(get("/lenta"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "10"))
                .andExpect(jsonPath("$.title").value("Consulta excedeu o tempo"));
    }

    @RestController
    static class ConsultaQueEstoura {
        @GetMapping("/lenta")
        String lenta() {
            throw new QueryTimeoutException("canceling statement due to user request");
        }
    }
}
