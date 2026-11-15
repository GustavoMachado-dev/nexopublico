package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import br.dev.gfmachado.nexopublico.infrastructure.security.RateLimitFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tetos da fila sob demanda. O banco é compartilhado entre os testes de integração: cada teste usa ids e um
 * recurso próprios e apaga o que inseriu.
 */
class OnDemandQueueIntegrationTest extends IntegrationTest {

    @Autowired OnDemandQueuePort queue;

    @AfterEach
    void clear() {
        jdbc.sql("DELETE FROM controle.fila_sob_demanda WHERE recurso = 'teste' OR id_externo LIKE '7700%'").update();
    }

    @Test
    void idOutOfRangeReturns400() throws Exception {
        mvc.perform(get("/api/proposicoes/{id}", 0)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/proposicoes/{id}", -5)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/proposicoes/{id}", 100_000_000)).andExpect(status().isBadRequest());
    }

    @Test
    void clientOverHourlyCapReturns429() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(get("/api/proposicoes/{id}", 770_000 + i).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.9"))
                    .andExpect(status().isAccepted());
        }
        mvc.perform(get("/api/proposicoes/{id}", 770_010).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.9"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "600"))
                .andExpect(jsonPath("$.limite").value("cota"))
                .andExpect(header().string("Cache-Control", "no-store"));
        assertThat(jdbc.sql("SELECT count(*) FROM controle.fila_sob_demanda WHERE id_externo = '770010'")
                .query(Integer.class).single()).isZero();
        // Sem cota, um id que já está na fila continua respondendo "em carga" (a página de espera recarrega).
        mvc.perform(get("/api/proposicoes/{id}", 770_000).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.9"))
                .andExpect(status().isAccepted());
        mvc.perform(get("/api/proposicoes/{id}", 770_010).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.10"))
                .andExpect(status().isAccepted());
    }

    @Test
    void fullQueueReturns503() throws Exception {
        jdbc.sql("""
                INSERT INTO controle.fila_sob_demanda (recurso, id_externo)
                SELECT 'teste', g::text FROM generate_series(1, 200) g
                """).update();
        mvc.perform(get("/api/proposicoes/{id}", 770_100))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "120"));
        assertThat(jdbc.sql("SELECT count(*) FROM controle.fila_sob_demanda WHERE id_externo = '770100'")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void deletesOnlyOldResolved() {
        jdbc.sql("""
                INSERT INTO controle.fila_sob_demanda (recurso, id_externo, status, processado_em) VALUES
                    ('teste', 'antigo-concluido', 'CONCLUIDO', now() - interval '40 days'),
                    ('teste', 'antigo-falhou',    'FALHOU',    now() - interval '31 days'),
                    ('teste', 'recente',          'CONCLUIDO', now() - interval '1 day'),
                    ('teste', 'pendente',         'PENDENTE',  null)
                """).update();
        assertThat(queue.deleteResolved(30)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT id_externo FROM controle.fila_sob_demanda WHERE recurso = 'teste' ORDER BY 1")
                .query(String.class).list()).containsExactly("pendente", "recente");
    }
}
