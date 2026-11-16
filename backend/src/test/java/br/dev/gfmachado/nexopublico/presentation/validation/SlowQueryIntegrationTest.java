package br.dev.gfmachado.nexopublico.presentation.validation;

import br.dev.gfmachado.nexopublico.IntegrationTest;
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
 * A query that exceeds the timeout: the read services have @Transactional(timeout = ...); the driver cancels the
 * statement in Postgres and the API responds 503 instead of 500.
 */
class SlowQueryIntegrationTest extends IntegrationTest {

    @Autowired PlatformTransactionManager transactions;

    @Test
    void transactionTimeoutCancelsDatabaseCommand() {
        TransactionTemplate reading = new TransactionTemplate(transactions);
        reading.setReadOnly(true);
        reading.setTimeout(1);

        assertThatThrownBy(() -> reading.executeWithoutResult(
                s -> jdbc.sql("SELECT pg_sleep(5)").query().singleValue()))
                .isInstanceOf(QueryTimeoutException.class);
    }

    @Test
    void timeoutBecomes503Response() throws Exception {
        MockMvc api = MockMvcBuilders.standaloneSetup(new QueryThatTimesOut())
                .setControllerAdvice(new ErrorHandling()).build();

        api.perform(get("/lenta"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "10"))
                .andExpect(jsonPath("$.title").value("Consulta excedeu o tempo"));
    }

    @RestController
    static class QueryThatTimesOut {
        @GetMapping("/lenta")
        String slow() {
            throw new QueryTimeoutException("canceling statement due to user request");
        }
    }
}
