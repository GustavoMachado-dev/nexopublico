package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Implements the API key usage port: accumulated daily request counts per key. */
@Component
public class ApiKeyUsageAdapter implements ApiKeyUsagePort {

    private final JdbcClient jdbc;

    public ApiKeyUsageAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void accumulate(List<Increment> increments) {
        // Few records per flush (one row per active key × day): the upsert adds to the existing total.
        for (Increment i : increments) {
            jdbc.sql("""
                    INSERT INTO conta.uso_chave_api (chave_id, dia, requisicoes) VALUES (:c, :d, :n)
                    ON CONFLICT (chave_id, dia) DO UPDATE SET requisicoes = conta.uso_chave_api.requisicoes + EXCLUDED.requisicoes
                    """)
                .param("c", i.keyId())
                .param("d", i.day())
                .param("n", i.requestCount())
            .update();
        }
    }

    @Override
    public List<KeyDay> usage(long userId, LocalDate since) {
        return jdbc.sql("""
                        SELECT u.chave_id, u.dia, u.requisicoes
                          FROM conta.uso_chave_api u
                          JOIN conta.chave_api c ON c.id = u.chave_id
                         WHERE c.usuario_id = :u AND u.dia >= :desde
                         ORDER BY u.chave_id, u.dia
                        """)
                    .param("u", userId)
                    .param("desde", since)
                    .query(
                        (rs, i) -> new KeyDay(
                            rs.getLong(1), 
                            rs.getObject(2, LocalDate.class), 
                            rs.getLong(3)
                        )
                    )
        .list();
    }
}
