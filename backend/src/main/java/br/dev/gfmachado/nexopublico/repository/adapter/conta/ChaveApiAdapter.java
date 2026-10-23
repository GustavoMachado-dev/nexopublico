package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.model.ChaveApi;
import br.dev.gfmachado.nexopublico.core.port.conta.ChaveApiPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class ChaveApiAdapter implements ChaveApiPorta {

    private final JdbcClient jdbc;

    public ChaveApiAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long criar(long usuarioId, String nome, String prefixo, byte[] hash) {
        return jdbc.sql("INSERT INTO conta.chave_api (usuario_id, nome, prefixo, hash) VALUES (:u, :n, :p, :h) RETURNING id")
                .param("u", usuarioId).param("n", nome).param("p", prefixo).param("h", hash).query(Long.class).single();
    }

    @Override
    public List<ChaveApi> ativas(long usuarioId) {
        return jdbc.sql("""
                        SELECT id, nome, prefixo, criada_em, ultimo_uso FROM conta.chave_api
                         WHERE usuario_id = :u AND revogada_em IS NULL ORDER BY criada_em DESC, id DESC
                        """)
                .param("u", usuarioId)
                .query((rs, i) -> new ChaveApi(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class),
                        rs.getObject(5, OffsetDateTime.class)))
                .list();
    }

    @Override
    public boolean revogar(long usuarioId, long id) {
        return jdbc.sql("UPDATE conta.chave_api SET revogada_em = now() WHERE usuario_id = :u AND id = :id AND revogada_em IS NULL")
                .param("u", usuarioId).param("id", id).update() == 1;
    }

    @Override
    public Optional<Long> ativaPorHash(byte[] hash) {
        return jdbc.sql("SELECT id FROM conta.chave_api WHERE hash = :h AND revogada_em IS NULL").param("h", hash).query(Long.class).optional();
    }

    @Override
    public void registrarUso(long id) {
        jdbc.sql("UPDATE conta.chave_api SET ultimo_uso = now() WHERE id = :id").param("id", id).update();
    }
}
