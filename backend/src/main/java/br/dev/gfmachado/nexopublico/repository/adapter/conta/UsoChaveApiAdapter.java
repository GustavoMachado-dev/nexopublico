package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.port.conta.UsoChaveApiPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Component
public class UsoChaveApiAdapter implements UsoChaveApiPorta {

    private final JdbcClient jdbc;

    public UsoChaveApiAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void acumular(List<Incremento> incrementos) {
        // Poucos registros por descarga (uma linha por chave ativa × dia): o upsert soma ao total existente.
        for (Incremento i : incrementos) {
            jdbc.sql("""
                    INSERT INTO conta.uso_chave_api (chave_id, dia, requisicoes) VALUES (:c, :d, :n)
                    ON CONFLICT (chave_id, dia) DO UPDATE SET requisicoes = conta.uso_chave_api.requisicoes + EXCLUDED.requisicoes
                    """)
                    .param("c", i.chaveId()).param("d", i.dia()).param("n", i.requisicoes()).update();
        }
    }

    @Override
    public List<DiaDeChave> uso(long usuarioId, LocalDate desde) {
        return jdbc.sql("""
                        SELECT u.chave_id, u.dia, u.requisicoes
                          FROM conta.uso_chave_api u
                          JOIN conta.chave_api c ON c.id = u.chave_id
                         WHERE c.usuario_id = :u AND u.dia >= :desde
                         ORDER BY u.chave_id, u.dia
                        """)
                .param("u", usuarioId).param("desde", desde)
                .query((rs, i) -> new DiaDeChave(rs.getLong(1), rs.getObject(2, LocalDate.class), rs.getLong(3)))
                .list();
    }
}
