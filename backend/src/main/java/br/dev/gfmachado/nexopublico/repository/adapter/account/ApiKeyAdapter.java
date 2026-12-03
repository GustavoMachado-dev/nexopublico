package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/** Implements the API key port: keys stored by hash, revocation and usage. */
@Component
public class ApiKeyAdapter implements ApiKeyPort {

    private final JdbcClient jdbc;

    public ApiKeyAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public OptionalLong create(long userId, String name, String prefix, byte[] hash, int limit) {
        // Locks the account's row: a concurrent creation for the same account waits here until this one commits.
        jdbc.sql("SELECT id FROM conta.usuario WHERE id = :u FOR NO KEY UPDATE")
                .param("u", userId)
                .query(Long.class)
        .optional();

        int active = jdbc.sql("SELECT count(*) FROM conta.chave_api WHERE usuario_id = :u AND revogada_em IS NULL")
                .param("u", userId)
                .query(Integer.class)
        .single();

        if (active >= limit) {
            return OptionalLong.empty();
        }

        long id = jdbc.sql("INSERT INTO conta.chave_api (usuario_id, nome, prefixo, hash) VALUES (:u, :n, :p, :h) RETURNING id")
                .param("u", userId)
                .param("n", name)
                .param("p", prefix)
                .param("h", hash)
                .query(Long.class)
        .single();

        return OptionalLong.of(id);
    }

    @Override
    public List<ApiKey> allActive(long userId) {
        return jdbc.sql("""
                        SELECT id, nome, prefixo, criada_em, ultimo_uso FROM conta.chave_api
                         WHERE usuario_id = :u AND revogada_em IS NULL ORDER BY criada_em DESC, id DESC
                        """)
                .param("u", userId)
                .query(
                    (rs, i) -> new ApiKey(
                        rs.getLong(1), 
                        rs.getString(2), 
                        rs.getString(3), 
                        rs.getObject(4, OffsetDateTime.class),
                        rs.getObject(5, OffsetDateTime.class)
                    )
                )
        .list();
    }

    @Override
    public boolean revoke(long userId, long id) {
        return jdbc.sql("UPDATE conta.chave_api SET revogada_em = now() WHERE usuario_id = :u AND id = :id AND revogada_em IS NULL")
                .param("u", userId)
                .param("id", id)
        .update() == 1;
    }

    @Override
    public Optional<Long> activeByHash(byte[] hash) {
        return jdbc.sql("SELECT id FROM conta.chave_api WHERE hash = :h AND revogada_em IS NULL")
                .param("h", hash)
                .query(Long.class)
        .optional();
    }

    @Override
    public void recordUsage(long id) {
        jdbc.sql("UPDATE conta.chave_api SET ultimo_uso = now() WHERE id = :id")
            .param("id", id)
        .update();
    }
}
