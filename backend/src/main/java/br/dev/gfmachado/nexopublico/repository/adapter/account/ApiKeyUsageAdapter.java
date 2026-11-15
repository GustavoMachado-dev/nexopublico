package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Component
public class ApiKeyUsageAdapter implements ApiKeyUsagePort {

    private final JdbcClient jdbc;

    public ApiKeyUsageAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void acumular(List<Increment> incrementos) {
        // Poucos registros por descarga (uma linha por chave ativa × dia): o upsert soma ao total existente.
        for (Increment i : incrementos) {
            jdbc.sql("""
                    INSERT INTO conta.uso_chave_api (chave_id, dia, requisicoes) VALUES (:c, :d, :n)
                    ON CONFLICT (chave_id, dia) DO UPDATE SET requisicoes = conta.uso_chave_api.requisicoes + EXCLUDED.requisicoes
                    """)
                    .param("c", i.chaveId()).param("d", i.dia()).param("n", i.requisicoes()).update();
        }
    }

    @Override
    public List<KeyDay> uso(long usuarioId, LocalDate desde) {
        return jdbc.sql("""
                        SELECT u.chave_id, u.dia, u.requisicoes
                          FROM conta.uso_chave_api u
                          JOIN conta.chave_api c ON c.id = u.chave_id
                         WHERE c.usuario_id = :u AND u.dia >= :desde
                         ORDER BY u.chave_id, u.dia
                        """)
                .param("u", usuarioId).param("desde", desde)
                .query((rs, i) -> new KeyDay(rs.getLong(1), rs.getObject(2, LocalDate.class), rs.getLong(3)))
                .list();
    }
}
